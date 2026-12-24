package com.smartcampus.audit.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "authentication_audit_logs")
public class AuthenticationAuditLogEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "actor_identifier", length = 60)
    private String actorIdentifier;

    @Column(name = "target_user_id")
    private UUID targetUserId;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "outcome", nullable = false, length = 20)
    private String outcome;

    @Column(name = "details", length = 255)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AuthenticationAuditLogEntity() {
    }

    public AuthenticationAuditLogEntity(
            UUID id,
            String actorIdentifier,
            UUID targetUserId,
            String eventType,
            String outcome,
            String details,
            Instant createdAt
    ) {
        this.id = id;
        this.actorIdentifier = actorIdentifier;
        this.targetUserId = targetUserId;
        this.eventType = eventType;
        this.outcome = outcome;
        this.details = details;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getActorIdentifier() {
        return actorIdentifier;
    }

    public UUID getTargetUserId() {
        return targetUserId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getOutcome() {
        return outcome;
    }

    public String getDetails() {
        return details;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
