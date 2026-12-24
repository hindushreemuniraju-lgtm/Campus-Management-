package com.smartcampus.student.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity mapped to {@code parents}.
 * Tracks WhatsApp messaging consent and consent update timestamp.
 */
@Entity
@Table(name = "parents")
public class ParentEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "full_name", nullable = false, length = 160)
    private String fullName;

    @Column(name = "mobile_number", nullable = false, length = 20)
    private String mobileNumber;

    @Column(name = "whatsapp_consent_given", nullable = false)
    private boolean whatsappConsentGiven;

    @Column(name = "consent_updated_at")
    private Instant consentUpdatedAt;

    protected ParentEntity() {
    }

    public ParentEntity(
            UUID id,
            String fullName,
            String mobileNumber,
            boolean whatsappConsentGiven,
            Instant consentUpdatedAt
    ) {
        this.id = id;
        this.fullName = fullName;
        this.mobileNumber = mobileNumber;
        this.whatsappConsentGiven = whatsappConsentGiven;
        this.consentUpdatedAt = consentUpdatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public boolean isWhatsappConsentGiven() {
        return whatsappConsentGiven;
    }

    public Instant getConsentUpdatedAt() {
        return consentUpdatedAt;
    }

    public void updateConsent(boolean consent, Instant updatedAt) {
        this.whatsappConsentGiven = consent;
        this.consentUpdatedAt = updatedAt;
    }
}
