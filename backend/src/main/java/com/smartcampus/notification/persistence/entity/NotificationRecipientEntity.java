package com.smartcampus.notification.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_recipients")
public class NotificationRecipientEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notification_id", nullable = false)
    private NotificationEntity notification;

    @Column(name = "recipient_user_id", nullable = false)
    private UUID recipientUserId;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected NotificationRecipientEntity() {
    }

    public NotificationRecipientEntity(
            UUID id,
            NotificationEntity notification,
            UUID recipientUserId,
            Instant createdAt
    ) {
        this.id = id;
        this.notification = notification;
        this.recipientUserId = recipientUserId;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public NotificationEntity getNotification() { return notification; }
    public UUID getRecipientUserId() { return recipientUserId; }
    public Instant getReadAt() { return readAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void markRead(Instant now) {
        if (this.readAt == null) {
            this.readAt = now;
        }
    }
}
