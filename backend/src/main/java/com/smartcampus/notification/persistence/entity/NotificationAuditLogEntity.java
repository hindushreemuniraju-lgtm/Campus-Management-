package com.smartcampus.notification.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_audit_logs")
public class NotificationAuditLogEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "actor_identifier", nullable = false, length = 64)
    private String actorIdentifier;

    @Column(name = "action_type", nullable = false, length = 50)
    private String actionType;

    @Column(name = "target_id")
    private UUID targetId;

    @Column(name = "details", length = 500)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected NotificationAuditLogEntity() {
    }

    public NotificationAuditLogEntity(
            UUID id,
            String actorIdentifier,
            String actionType,
            UUID targetId,
            String details,
            Instant createdAt
    ) {
        this.id = id;
        this.actorIdentifier = actorIdentifier;
        this.actionType = actionType;
        this.targetId = targetId;
        this.details = details;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getActorIdentifier() { return actorIdentifier; }
    public String getActionType() { return actionType; }
    public UUID getTargetId() { return targetId; }
    public String getDetails() { return details; }
    public Instant getCreatedAt() { return createdAt; }
}
