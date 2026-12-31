package com.smartcampus.notification.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.domain.RecipientType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_outbox")
public class NotificationOutboxEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private NotificationEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private NotificationChannel channel;

    @Column(name = "deduplication_key", nullable = false, unique = true, length = 180)
    private String deduplicationKey;

    @Column(name = "recipient_user_id")
    private UUID recipientUserId;

    @Column(name = "recipient_contact", length = 160)
    private String recipientContact;

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_type", nullable = false, length = 30)
    private RecipientType recipientType;

    @Column(name = "subject", length = 200)
    private String subject;

    @Column(name = "payload_json", nullable = false, columnDefinition = "TEXT")
    private String payloadJson;

    @Column(name = "reference_type", length = 50)
    private String referenceType;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "mandatory_security", nullable = false)
    private boolean mandatorySecurity;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 25)
    private DeliveryStatus deliveryStatus;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "claimed_by", length = 80)
    private String claimedBy;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    @Column(name = "claim_expires_at")
    private Instant claimExpiresAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "provider_message_id", length = 120)
    private String providerMessageId;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected NotificationOutboxEntity() {
    }

    public NotificationOutboxEntity(
            UUID id,
            NotificationEventType eventType,
            NotificationChannel channel,
            String deduplicationKey,
            UUID recipientUserId,
            String recipientContact,
            RecipientType recipientType,
            String subject,
            String payloadJson,
            String referenceType,
            UUID referenceId,
            boolean mandatorySecurity,
            int maxAttempts,
            Instant nextAttemptAt,
            Instant expiresAt
    ) {
        this.id = id;
        this.eventType = eventType;
        this.channel = channel;
        this.deduplicationKey = deduplicationKey;
        this.recipientUserId = recipientUserId;
        this.recipientContact = recipientContact;
        this.recipientType = recipientType;
        this.subject = subject;
        this.payloadJson = payloadJson;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.mandatorySecurity = mandatorySecurity;
        this.deliveryStatus = DeliveryStatus.PENDING;
        this.attemptCount = 0;
        this.maxAttempts = maxAttempts;
        this.nextAttemptAt = nextAttemptAt;
        this.expiresAt = expiresAt;
    }

    public UUID getId() { return id; }
    public NotificationEventType getEventType() { return eventType; }
    public NotificationChannel getChannel() { return channel; }
    public String getDeduplicationKey() { return deduplicationKey; }
    public UUID getRecipientUserId() { return recipientUserId; }
    public String getRecipientContact() { return recipientContact; }
    public RecipientType getRecipientType() { return recipientType; }
    public String getSubject() { return subject; }
    public String getPayloadJson() { return payloadJson; }
    public String getReferenceType() { return referenceType; }
    public UUID getReferenceId() { return referenceId; }
    public boolean isMandatorySecurity() { return mandatorySecurity; }
    public DeliveryStatus getDeliveryStatus() { return deliveryStatus; }
    public int getAttemptCount() { return attemptCount; }
    public int getMaxAttempts() { return maxAttempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getClaimedBy() { return claimedBy; }
    public Instant getClaimedAt() { return claimedAt; }
    public Instant getClaimExpiresAt() { return claimExpiresAt; }
    public String getLastError() { return lastError; }
    public String getProviderMessageId() { return providerMessageId; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCompletedAt() { return completedAt; }

    public void claim(String workerId, Instant now, Instant leaseExpiresAt) {
        this.deliveryStatus = DeliveryStatus.PROCESSING;
        this.claimedBy = workerId;
        this.claimedAt = now;
        this.claimExpiresAt = leaseExpiresAt;
    }

    public void markDelivered(DeliveryStatus status, String providerMessageId, Instant now) {
        this.attemptCount++;
        this.deliveryStatus = status;
        this.providerMessageId = providerMessageId;
        this.claimedBy = null;
        this.claimedAt = null;
        this.claimExpiresAt = null;
        this.lastError = null;
        this.completedAt = now;
    }

    public void markSkipped(String reason, Instant now) {
        this.deliveryStatus = DeliveryStatus.SKIPPED;
        this.lastError = reason;
        this.claimedBy = null;
        this.claimedAt = null;
        this.claimExpiresAt = null;
        this.completedAt = now;
    }

    public void purgeSensitivePayload(String redactedPayloadJson) {
        this.payloadJson = redactedPayloadJson;
    }

    public void requeueForRetry(Instant nextAttemptAt) {
        this.deliveryStatus = DeliveryStatus.PENDING;
        this.attemptCount = 0;
        this.nextAttemptAt = nextAttemptAt;
        this.claimedBy = null;
        this.claimedAt = null;
        this.claimExpiresAt = null;
        this.completedAt = null;
        this.lastError = null;
    }

    public void scheduleRetry(String error, Instant nextAttemptAt) {
        this.attemptCount++;
        this.deliveryStatus = DeliveryStatus.RETRY_SCHEDULED;
        this.lastError = error != null && error.length() > 490 ? error.substring(0, 490) : error;
        this.nextAttemptAt = nextAttemptAt;
        this.claimedBy = null;
        this.claimedAt = null;
        this.claimExpiresAt = null;
    }

    public void markPermanentFailure(String error, Instant now) {
        this.attemptCount++;
        this.deliveryStatus = DeliveryStatus.FAILED;
        this.lastError = error != null && error.length() > 490 ? error.substring(0, 490) : error;
        this.claimedBy = null;
        this.claimedAt = null;
        this.claimExpiresAt = null;
        this.completedAt = now;
    }

    public void resetForAdminRetry(Instant now) {
        this.deliveryStatus = DeliveryStatus.PENDING;
        this.nextAttemptAt = now;
        this.claimedBy = null;
        this.claimedAt = null;
        this.claimExpiresAt = null;
        this.completedAt = null;
    }
}
