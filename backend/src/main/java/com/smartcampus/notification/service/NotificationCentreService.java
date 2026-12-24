package com.smartcampus.notification.service;

import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationCategory;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.dto.NotificationDtos.AdminNotificationOverviewDto;
import com.smartcampus.notification.dto.NotificationDtos.ChannelDeliverySummaryDto;
import com.smartcampus.notification.dto.NotificationDtos.DeliveryAttemptViewDto;
import com.smartcampus.notification.dto.NotificationDtos.OutboxDeliveryViewDto;
import com.smartcampus.notification.dto.NotificationDtos.RegisterPushDeviceRequest;
import com.smartcampus.notification.dto.NotificationDtos.UnreadCountDto;
import com.smartcampus.notification.dto.NotificationDtos.UserNotificationDto;
import com.smartcampus.notification.persistence.entity.NotificationAuditLogEntity;
import com.smartcampus.notification.persistence.entity.NotificationEntity;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import com.smartcampus.notification.persistence.entity.NotificationRecipientEntity;
import com.smartcampus.notification.persistence.entity.PushDeviceRegistrationEntity;
import com.smartcampus.notification.persistence.repository.NotificationAuditLogJpaRepository;
import com.smartcampus.notification.persistence.repository.NotificationDeliveryAttemptJpaRepository;
import com.smartcampus.notification.persistence.repository.NotificationOutboxJpaRepository;
import com.smartcampus.notification.persistence.repository.NotificationRecipientJpaRepository;
import com.smartcampus.notification.persistence.repository.PushDeviceRegistrationJpaRepository;
import com.smartcampus.security.TokenUtil;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationCentreService {

    private final NotificationRecipientJpaRepository recipientRepository;
    private final NotificationOutboxJpaRepository outboxRepository;
    private final NotificationDeliveryAttemptJpaRepository attemptRepository;
    private final NotificationAuditLogJpaRepository auditLogRepository;
    private final PushDeviceRegistrationJpaRepository deviceRepository;
    private final Clock clock;

    public NotificationCentreService(
            NotificationRecipientJpaRepository recipientRepository,
            NotificationOutboxJpaRepository outboxRepository,
            NotificationDeliveryAttemptJpaRepository attemptRepository,
            NotificationAuditLogJpaRepository auditLogRepository,
            PushDeviceRegistrationJpaRepository deviceRepository,
            Clock clock
    ) {
        this.recipientRepository = recipientRepository;
        this.outboxRepository = outboxRepository;
        this.attemptRepository = attemptRepository;
        this.auditLogRepository = auditLogRepository;
        this.deviceRepository = deviceRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<UserNotificationDto> getInbox(
            UUID userId,
            boolean unreadOnly,
            NotificationCategory category,
            int page,
            int size
    ) {
        List<NotificationEventType> types = category == null
                ? null
                : Arrays.stream(NotificationEventType.values())
                        .filter(t -> t.category() == category)
                        .toList();
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by("createdAt").descending());
        return recipientRepository.findUserInbox(userId, unreadOnly, types, pageable)
                .map(this::toUserDto);
    }

    @Transactional(readOnly = true)
    public UnreadCountDto getUnreadCount(UUID userId) {
        return new UnreadCountDto(recipientRepository.countByRecipientUserIdAndReadAtIsNull(userId));
    }

    @Transactional
    public UserNotificationDto markRead(UUID recipientId, UUID userId) {
        NotificationRecipientEntity rec = recipientRepository.findByIdAndRecipientUserId(recipientId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        rec.markRead(clock.instant());
        recipientRepository.save(rec);
        return toUserDto(rec);
    }

    @Transactional
    public int markAllRead(UUID userId) {
        return recipientRepository.markAllReadForUser(userId, clock.instant());
    }

    @Transactional
    public UUID registerPushDevice(UUID userId, RegisterPushDeviceRequest req) {
        String platform = req.platform().trim().toUpperCase();
        if (!platform.equals("WEB") && !platform.equals("ANDROID") && !platform.equals("IOS")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Platform must be WEB, ANDROID, or IOS");
        }
        String hash = TokenUtil.sha256Hex(req.deviceToken().trim());
        PushDeviceRegistrationEntity existing = deviceRepository.findByDeviceTokenHash(hash).orElse(null);
        if (existing != null) {
            if (!existing.getUserId().equals(userId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Device token already registered to another user");
            }
            return existing.getId();
        }
        PushDeviceRegistrationEntity saved = deviceRepository.save(new PushDeviceRegistrationEntity(
                UUID.randomUUID(), userId, platform, hash, clock.instant()));
        return saved.getId();
    }

    @Transactional
    public void revokePushDevice(UUID userId, UUID deviceId) {
        PushDeviceRegistrationEntity entity = deviceRepository.findById(deviceId)
                .filter(d -> d.getUserId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Push device not found"));
        entity.revoke(clock.instant());
        deviceRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public AdminNotificationOverviewDto getAdminOverview() {
        long pending = outboxRepository.countByDeliveryStatus(DeliveryStatus.PENDING);
        long retry = outboxRepository.countByDeliveryStatus(DeliveryStatus.RETRY_SCHEDULED);
        long delivered = outboxRepository.countByDeliveryStatus(DeliveryStatus.DELIVERED)
                + outboxRepository.countByDeliveryStatus(DeliveryStatus.ACCEPTED);
        long failed = outboxRepository.countByDeliveryStatus(DeliveryStatus.FAILED);
        long skipped = outboxRepository.countByDeliveryStatus(DeliveryStatus.SKIPPED);
        Instant oldest = outboxRepository.findOldestPendingCreatedAt();

        Map<NotificationChannel, long[]> byChannelMap = new EnumMap<>(NotificationChannel.class);
        for (NotificationChannel ch : NotificationChannel.values()) {
            byChannelMap.put(ch, new long[5]); // [pending, retry, acceptedOrDelivered, failed, skipped]
        }
        for (Object[] row : outboxRepository.countByChannelAndStatus()) {
            NotificationChannel ch = (NotificationChannel) row[0];
            DeliveryStatus st = (DeliveryStatus) row[1];
            long count = ((Number) row[2]).longValue();
            long[] arr = byChannelMap.get(ch);
            if (st == DeliveryStatus.PENDING || st == DeliveryStatus.PROCESSING) arr[0] += count;
            else if (st == DeliveryStatus.RETRY_SCHEDULED) arr[1] += count;
            else if (st == DeliveryStatus.DELIVERED || st == DeliveryStatus.ACCEPTED) arr[2] += count;
            else if (st == DeliveryStatus.FAILED) arr[3] += count;
            else if (st == DeliveryStatus.SKIPPED) arr[4] += count;
        }

        List<ChannelDeliverySummaryDto> byChannel = new ArrayList<>();
        for (NotificationChannel ch : NotificationChannel.values()) {
            long[] a = byChannelMap.get(ch);
            byChannel.add(new ChannelDeliverySummaryDto(ch, a[0], a[1], a[2], a[3], a[4]));
        }

        return new AdminNotificationOverviewDto(pending, retry, delivered, failed, skipped, oldest, byChannel);
    }

    @Transactional(readOnly = true)
    public Page<OutboxDeliveryViewDto> listDeliveries(
            NotificationChannel channel,
            DeliveryStatus status,
            int page,
            int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<NotificationOutboxEntity> res = (channel != null && status != null)
                ? outboxRepository.findByChannelAndDeliveryStatusOrderByCreatedAtDesc(channel, status, pageable)
                : outboxRepository.findAllByOrderByCreatedAtDesc(pageable);

        return res.map(o -> new OutboxDeliveryViewDto(
                o.getId(),
                o.getEventType(),
                o.getChannel(),
                o.getRecipientType(),
                maskContact(o.getRecipientContact()),
                o.isMandatorySecurity() ? "[REDACTED SECURITY SUBJECT]" : o.getSubject(),
                o.getDeliveryStatus(),
                o.getAttemptCount(),
                o.getMaxAttempts(),
                o.getNextAttemptAt(),
                o.getLastError(),
                o.getProviderMessageId(),
                o.getCreatedAt(),
                o.getCompletedAt()
        ));
    }

    @Transactional(readOnly = true)
    public Page<DeliveryAttemptViewDto> listRecentAttempts(int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        return attemptRepository.findAllByOrderByAttemptedAtDesc(pageable).map(a -> new DeliveryAttemptViewDto(
                a.getId(),
                a.getOutbox().getId(),
                a.getAttemptNumber(),
                a.getProviderName(),
                a.getOutcomeStatus(),
                a.getProviderMessageId(),
                a.getErrorSummary(),
                a.getAttemptedAt(),
                a.getDurationMs()
        ));
    }

    @Transactional
    public OutboxDeliveryViewDto retryDelivery(UUID outboxId, String adminActor) {
        NotificationOutboxEntity outbox = outboxRepository.findByIdForUpdate(outboxId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Outbox record not found"));

        Instant now = clock.instant();
        if (outbox.getDeliveryStatus() == DeliveryStatus.DELIVERED || outbox.getDeliveryStatus() == DeliveryStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already delivered notifications cannot be retried");
        }
        if (outbox.isMandatorySecurity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Security token deliveries cannot be manually retried by administrators");
        }
        if (outbox.getExpiresAt() != null && !now.isBefore(outbox.getExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Expired notifications cannot be retried");
        }

        outbox.resetForAdminRetry(now);
        outboxRepository.save(outbox);

        auditLogRepository.save(new NotificationAuditLogEntity(
                UUID.randomUUID(),
                adminActor,
                "ADMIN_OUTBOX_RETRY",
                outboxId,
                "Queued outbox retry for event " + outbox.getEventType(),
                now
        ));

        return new OutboxDeliveryViewDto(
                outbox.getId(),
                outbox.getEventType(),
                outbox.getChannel(),
                outbox.getRecipientType(),
                maskContact(outbox.getRecipientContact()),
                outbox.getSubject(),
                outbox.getDeliveryStatus(),
                outbox.getAttemptCount(),
                outbox.getMaxAttempts(),
                outbox.getNextAttemptAt(),
                outbox.getLastError(),
                outbox.getProviderMessageId(),
                outbox.getCreatedAt(),
                outbox.getCompletedAt()
        );
    }

    private UserNotificationDto toUserDto(NotificationRecipientEntity r) {
        NotificationEntity n = r.getNotification();
        return new UserNotificationDto(
                r.getId(),
                n.getId(),
                n.getEventType(),
                n.getEventType().category(),
                n.getTitle(),
                n.getMessage(),
                n.getPriority(),
                n.getActionUrl(),
                r.getReadAt() != null,
                r.getReadAt(),
                r.getCreatedAt()
        );
    }

    public static String maskContact(String raw) {
        if (raw == null || raw.isBlank()) return "—";
        int at = raw.indexOf('@');
        if (at > 1) {
            return raw.substring(0, 2) + "***" + raw.substring(at);
        }
        if (raw.length() > 4) {
            return "******" + raw.substring(raw.length() - 4);
        }
        return "****";
    }
}
