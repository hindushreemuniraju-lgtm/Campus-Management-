package com.smartcampus.notification.persistence.entity;

import com.smartcampus.notification.domain.DeliveryStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_delivery_attempts")
public class NotificationDeliveryAttemptEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "outbox_id", nullable = false)
    private NotificationOutboxEntity outbox;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(name = "provider_name", nullable = false, length = 60)
    private String providerName;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome_status", nullable = false, length = 25)
    private DeliveryStatus outcomeStatus;

    @Column(name = "provider_message_id", length = 120)
    private String providerMessageId;

    @Column(name = "error_summary", length = 500)
    private String errorSummary;

    @Column(name = "attempted_at", nullable = false, updatable = false)
    private Instant attemptedAt;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    protected NotificationDeliveryAttemptEntity() {
    }

    public NotificationDeliveryAttemptEntity(
            UUID id,
            NotificationOutboxEntity outbox,
            int attemptNumber,
            String providerName,
            DeliveryStatus outcomeStatus,
            String providerMessageId,
            String errorSummary,
            Instant attemptedAt,
            long durationMs
    ) {
        this.id = id;
        this.outbox = outbox;
        this.attemptNumber = attemptNumber;
        this.providerName = providerName;
        this.outcomeStatus = outcomeStatus;
        this.providerMessageId = providerMessageId;
        this.errorSummary = errorSummary;
        this.attemptedAt = attemptedAt;
        this.durationMs = durationMs;
    }

    public UUID getId() { return id; }
    public NotificationOutboxEntity getOutbox() { return outbox; }
    public int getAttemptNumber() { return attemptNumber; }
    public String getProviderName() { return providerName; }
    public DeliveryStatus getOutcomeStatus() { return outcomeStatus; }
    public String getProviderMessageId() { return providerMessageId; }
    public String getErrorSummary() { return errorSummary; }
    public Instant getAttemptedAt() { return attemptedAt; }
    public long getDurationMs() { return durationMs; }
}
