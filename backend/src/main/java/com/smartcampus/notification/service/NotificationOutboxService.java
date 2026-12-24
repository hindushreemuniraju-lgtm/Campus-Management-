package com.smartcampus.notification.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.domain.NotificationPriority;
import com.smartcampus.notification.domain.RecipientType;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import com.smartcampus.notification.persistence.repository.NotificationOutboxJpaRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enqueues notification events into {@code notification_outbox} within the caller's database transaction.
 * Guarantees atomicity with the originating academic or authentication transaction.
 */
@Service
public class NotificationOutboxService {

    private final NotificationOutboxJpaRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final int defaultMaxAttempts;

    public NotificationOutboxService(
            NotificationOutboxJpaRepository outboxRepository,
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${smartcampus.notifications.outbox.max-attempts:5}") int defaultMaxAttempts
    ) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.defaultMaxAttempts = defaultMaxAttempts;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void enqueue(
            NotificationEventType eventType,
            NotificationChannel channel,
            String deduplicationKey,
            UUID recipientUserId,
            String recipientContact,
            RecipientType recipientType,
            String subject,
            Map<String, Object> payload,
            String referenceType,
            UUID referenceId,
            Instant expiresAt
    ) {
        if (outboxRepository.existsByDeduplicationKey(deduplicationKey)) {
            return;
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize notification payload", ex);
        }
        NotificationOutboxEntity entity = new NotificationOutboxEntity(
                UUID.randomUUID(),
                eventType,
                channel,
                deduplicationKey,
                recipientUserId,
                recipientContact,
                recipientType,
                subject,
                json,
                referenceType,
                referenceId,
                eventType.isMandatorySecurity(),
                defaultMaxAttempts,
                clock.instant(),
                expiresAt
        );
        outboxRepository.save(entity);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void enqueueInApp(
            NotificationEventType eventType,
            String deduplicationKey,
            UUID recipientUserId,
            String title,
            String message,
            NotificationPriority priority,
            String actionUrl,
            String referenceType,
            UUID referenceId,
            Instant expiresAt
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        payload.put("message", message);
        payload.put("priority", priority != null ? priority.name() : NotificationPriority.NORMAL.name());
        if (actionUrl != null) {
            payload.put("actionUrl", actionUrl);
        }
        enqueue(
                eventType,
                NotificationChannel.IN_APP,
                deduplicationKey,
                recipientUserId,
                null,
                RecipientType.USER,
                title,
                payload,
                referenceType,
                referenceId,
                expiresAt
        );
    }
}
