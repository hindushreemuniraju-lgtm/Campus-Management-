package com.smartcampus.auth.service;

import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.AccountActivationTokenEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.AccountActivationTokenJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.persistence.repository.NotificationOutboxJpaRepository;
import com.smartcampus.notification.service.AcademicNotificationEventPublisher;
import com.smartcampus.security.TokenUtil;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Automated activation reminder service (default 3-day and 6-day reminders).
 * Automatically stops once an account leaves PENDING_ACTIVATION.
 */
@Service
public class ActivationReminderService {

    private final UserJpaRepository userRepository;
    private final AccountActivationTokenJpaRepository tokenRepository;
    private final NotificationOutboxJpaRepository outboxRepository;
    private final AcademicNotificationEventPublisher eventPublisher;
    private final Clock clock;
    private final long reminderDay1;
    private final long reminderDay2;
    private final long activationTtlDays;

    public ActivationReminderService(
            UserJpaRepository userRepository,
            AccountActivationTokenJpaRepository tokenRepository,
            NotificationOutboxJpaRepository outboxRepository,
            AcademicNotificationEventPublisher eventPublisher,
            Clock clock,
            @Value("${smartcampus.auth.activation-reminder-day1:3}") long reminderDay1,
            @Value("${smartcampus.auth.activation-reminder-day2:6}") long reminderDay2,
            @Value("${smartcampus.auth.activation-token-ttl-days:7}") long activationTtlDays
    ) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.outboxRepository = outboxRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.reminderDay1 = Math.max(1L, reminderDay1);
        this.reminderDay2 = Math.max(this.reminderDay1 + 1L, reminderDay2);
        this.activationTtlDays = Math.max(1L, activationTtlDays);
    }

    @Scheduled(fixedDelayString = "${smartcampus.auth.activation-reminder-poll-ms:3600000}")
    @Transactional
    public int processPendingReminders() {
        Instant now = clock.instant();
        List<UserEntity> pendingUsers = userRepository.findAll().stream()
                .filter(u -> u.getAccountStatus() == AccountStatus.PENDING_ACTIVATION)
                .toList();

        int sent = 0;
        for (UserEntity user : pendingUsers) {
            if (user.getCreatedAt() == null) continue;
            long ageDays = Duration.between(user.getCreatedAt(), now).toDays();
            int targetDay = ageDays >= reminderDay2 ? (int) reminderDay2
                    : (ageDays >= reminderDay1 ? (int) reminderDay1 : 0);
            if (targetDay == 0) continue;

            String dedupKey = "REMIND" + targetDay + ":" + user.getId();
            if (outboxRepository.existsByDeduplicationKey(dedupKey)) {
                continue;
            }

            // Issue a fresh valid token so the reminder link works immediately
            String rawToken = TokenUtil.generateRawToken();
            tokenRepository.invalidateActiveTokensForUser(user.getId(), now);
            Instant expiresAt = now.plus(Duration.ofDays(activationTtlDays));
            tokenRepository.save(new AccountActivationTokenEntity(
                    UUID.randomUUID(),
                    user,
                    TokenUtil.sha256Hex(rawToken),
                    expiresAt,
                    now
            ));
            eventPublisher.publishAccountActivationReminder(user, expiresAt, rawToken, targetDay);
            sent++;
        }
        return sent;
    }
}
