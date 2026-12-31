package com.smartcampus.notification.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.attendance.persistence.entity.AttendanceRecordEntity;
import com.smartcampus.attendance.persistence.repository.AttendanceRecordJpaRepository;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.AttendanceStatus;
import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.persistence.entity.NotificationDeliveryAttemptEntity;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import com.smartcampus.notification.persistence.repository.NotificationDeliveryAttemptJpaRepository;
import com.smartcampus.notification.persistence.repository.NotificationOutboxJpaRepository;
import com.smartcampus.notification.provider.NotificationDeliveryProvider;
import com.smartcampus.notification.provider.NotificationDeliveryProvider.DeliveryResult;
import com.smartcampus.notification.provider.NotificationProviderFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Bounded background outbox worker with pessimistic claim locking, stale-claim recovery,
 * pre-delivery academic state re-verification, and exponential backoff with jitter.
 */
@Component
public class NotificationOutboxWorker {

    private final NotificationOutboxJpaRepository outboxRepository;
    private final NotificationDeliveryAttemptJpaRepository attemptRepository;
    private final NotificationProviderFactory providerFactory;
    private final NotificationPreferenceService preferenceService;
    private final AttendanceRecordJpaRepository attendanceRecordRepository;
    private final UserJpaRepository userRepository;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate txTemplate;
    private final Clock clock;
    private final boolean workerEnabled;
    private final int batchSize;
    private final long claimLeaseSeconds;
    private final String workerId;

    public NotificationOutboxWorker(
            NotificationOutboxJpaRepository outboxRepository,
            NotificationDeliveryAttemptJpaRepository attemptRepository,
            NotificationProviderFactory providerFactory,
            NotificationPreferenceService preferenceService,
            AttendanceRecordJpaRepository attendanceRecordRepository,
            UserJpaRepository userRepository,
            ObjectMapper objectMapper,
            PlatformTransactionManager txManager,
            Clock clock,
            @Value("${smartcampus.notifications.outbox.worker-enabled:true}") boolean workerEnabled,
            @Value("${smartcampus.notifications.outbox.batch-size:25}") int batchSize,
            @Value("${smartcampus.notifications.outbox.claim-lease-seconds:120}") long claimLeaseSeconds
    ) {
        this.outboxRepository = outboxRepository;
        this.attemptRepository = attemptRepository;
        this.providerFactory = providerFactory;
        this.preferenceService = preferenceService;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.txTemplate = new TransactionTemplate(txManager);
        this.clock = clock;
        this.workerEnabled = workerEnabled;
        this.batchSize = Math.max(1, Math.min(batchSize, 100));
        this.claimLeaseSeconds = claimLeaseSeconds;
        this.workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Scheduled(fixedDelayString = "${smartcampus.notifications.outbox.poll-delay-ms:5000}")
    public void scheduledPoll() {
        if (!workerEnabled) {
            return;
        }
        processBatch();
    }

    public int processBatch() {
        List<UUID> eligibleIds = txTemplate.execute(status ->
                outboxRepository.findEligibleOutboxIds(clock.instant(), PageRequest.of(0, batchSize)));
        if (eligibleIds == null || eligibleIds.isEmpty()) {
            return 0;
        }
        int processed = 0;
        for (UUID id : eligibleIds) {
            if (processSingle(id)) {
                processed++;
            }
        }
        return processed;
    }

    public boolean processSingle(UUID outboxId) {
        NotificationOutboxEntity claimed = txTemplate.execute(status -> {
            NotificationOutboxEntity o = outboxRepository.findByIdForUpdate(outboxId).orElse(null);
            if (o == null) return null;
            Instant now = clock.instant();
            boolean eligiblePending = (o.getDeliveryStatus() == DeliveryStatus.PENDING
                    || o.getDeliveryStatus() == DeliveryStatus.RETRY_SCHEDULED)
                    && !o.getNextAttemptAt().isAfter(now);
            boolean staleClaim = o.getDeliveryStatus() == DeliveryStatus.PROCESSING
                    && o.getClaimExpiresAt() != null
                    && !o.getClaimExpiresAt().isAfter(now);
            if (!eligiblePending && !staleClaim) {
                return null;
            }
            o.claim(workerId, now, now.plusSeconds(claimLeaseSeconds));
            return outboxRepository.save(o);
        });

        if (claimed == null) {
            return false;
        }

        long startMs = System.currentTimeMillis();
        Instant now = clock.instant();
        NotificationDeliveryProvider provider = providerFactory.getProvider(claimed.getChannel());

        DeliveryResult result = evaluatePreconditions(claimed, now);
        if (result == null) {
            try {
                result = provider.deliver(claimed);
            } catch (Exception ex) {
                result = DeliveryResult.transientFailure("Provider exception: " + ex.getMessage());
            }
        }

        long durationMs = Math.max(0L, System.currentTimeMillis() - startMs);
        DeliveryResult finalResult = result;

        txTemplate.executeWithoutResult(status -> {
            NotificationOutboxEntity current = outboxRepository.findByIdForUpdate(outboxId).orElse(null);
            if (current == null) return;

            int attemptNum = current.getAttemptCount() + 1;
            attemptRepository.save(new NotificationDeliveryAttemptEntity(
                    UUID.randomUUID(),
                    current,
                    attemptNum,
                    provider.providerName(),
                    finalResult.status(),
                    finalResult.providerMessageId(),
                    finalResult.errorMessage(),
                    now,
                    durationMs
            ));

            if (finalResult.status() == DeliveryStatus.DELIVERED || finalResult.status() == DeliveryStatus.ACCEPTED) {
                current.markDelivered(finalResult.status(), finalResult.providerMessageId(), now);
                purgeSensitiveTokenIfInvitation(current);
            } else if (finalResult.status() == DeliveryStatus.SKIPPED) {
                current.markSkipped(finalResult.errorMessage(), now);
                purgeSensitiveTokenIfInvitation(current);
            } else if (finalResult.retryable() && attemptNum < current.getMaxAttempts()) {
                current.scheduleRetry(finalResult.errorMessage(), computeNextRetry(now, attemptNum));
            } else {
                current.markPermanentFailure(finalResult.errorMessage(), now);
                purgeSensitiveTokenIfInvitation(current);
            }
            outboxRepository.save(current);
        });
        return true;
    }

    private void purgeSensitiveTokenIfInvitation(NotificationOutboxEntity current) {
        if ((current.getEventType() != NotificationEventType.ACCOUNT_INVITATION
                && current.getEventType() != NotificationEventType.PASSWORD_RESET)
                || current.getPayloadJson() == null) {
            return;
        }
        try {
            Map<String, Object> map = objectMapper.readValue(
                    current.getPayloadJson(), new TypeReference<Map<String, Object>>() {});
            boolean changed = false;
            if (map.containsKey("activationUrl") || map.containsKey("rawToken")) {
                map.put("activationUrl", "[PURGED_AFTER_DELIVERY]");
                map.remove("rawToken");
                map.remove("htmlBody");
                changed = true;
            }
            if (map.containsKey("resetUrl")) {
                map.put("resetUrl", "[PURGED_AFTER_DELIVERY]");
                map.remove("htmlBody");
                changed = true;
            }
            if (changed) {
                current.purgeSensitivePayload(objectMapper.writeValueAsString(map));
            }
        } catch (Exception ignored) {
            // Keep existing payload if non-JSON
        }
    }

    private DeliveryResult evaluatePreconditions(NotificationOutboxEntity outbox, Instant now) {
        if (outbox.getExpiresAt() != null && !now.isBefore(outbox.getExpiresAt())) {
            return DeliveryResult.skipped("Notification expired prior to delivery");
        }
        if (outbox.getEventType() == NotificationEventType.ACCOUNT_INVITATION && outbox.getRecipientUserId() != null) {
            UserEntity targetUser = userRepository.findById(outbox.getRecipientUserId()).orElse(null);
            if (targetUser == null || targetUser.getAccountStatus() != AccountStatus.PENDING_ACTIVATION) {
                return DeliveryResult.skipped("Account is already activated or disabled; invitation/reminder cancelled");
            }
        }
        if (!outbox.isMandatorySecurity() && outbox.getRecipientUserId() != null) {
            boolean enabled = preferenceService.isChannelEnabled(
                    outbox.getRecipientUserId(), outbox.getChannel(), outbox.getEventType().category());
            if (!enabled) {
                return DeliveryResult.skipped("Skipped per user notification preference");
            }
        }
        if (outbox.getEventType() == NotificationEventType.ATTENDANCE_ABSENT && outbox.getReferenceId() != null) {
            AttendanceRecordEntity rec = attendanceRecordRepository.findById(outbox.getReferenceId()).orElse(null);
            if (rec == null || rec.getCurrentStatus() != AttendanceStatus.ABSENT) {
                return DeliveryResult.skipped("Attendance absence no longer active (corrected to PRESENT)");
            }
            Instant submittedAt = rec.getSession().getOriginalSubmittedAt();
            if (submittedAt != null && !now.isBefore(submittedAt.plus(Duration.ofHours(24)))) {
                return DeliveryResult.skipped("24-hour attendance correction window has already expired");
            }
        }
        return null;
    }

    public static Instant computeNextRetry(Instant now, int attemptNumber) {
        long baseSeconds = 15L * (1L << Math.min(attemptNumber - 1, 8)); // 15s, 30s, 60s, 120s...
        long capped = Math.min(baseSeconds, 3600L);
        long jitter = ThreadLocalRandom.current().nextLong(0, Math.max(1L, capped / 5));
        return now.plusSeconds(capped + jitter);
    }
}
