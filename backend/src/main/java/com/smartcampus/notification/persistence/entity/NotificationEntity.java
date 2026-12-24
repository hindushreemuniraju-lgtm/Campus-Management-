package com.smartcampus.notification.persistence.entity;

import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.domain.NotificationPriority;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class NotificationEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private NotificationEventType eventType;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "message", nullable = false, columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private NotificationPriority priority;

    @Column(name = "action_url", length = 255)
    private String actionUrl;

    @Column(name = "reference_type", length = 50)
    private String referenceType;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "deduplication_key", length = 160)
    private String deduplicationKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected NotificationEntity() {
    }

    public NotificationEntity(
            UUID id,
            NotificationEventType eventType,
            String title,
            String message,
            NotificationPriority priority,
            String actionUrl,
            String referenceType,
            UUID referenceId,
            String deduplicationKey,
            Instant createdAt,
            Instant expiresAt
    ) {
        this.id = id;
        this.eventType = eventType;
        this.title = title;
        this.message = message;
        this.priority = priority;
        this.actionUrl = actionUrl;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.deduplicationKey = deduplicationKey;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public UUID getId() { return id; }
    public NotificationEventType getEventType() { return eventType; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public NotificationPriority getPriority() { return priority; }
    public String getActionUrl() { return actionUrl; }
    public String getReferenceType() { return referenceType; }
    public UUID getReferenceId() { return referenceId; }
    public String getDeduplicationKey() { return deduplicationKey; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
}
