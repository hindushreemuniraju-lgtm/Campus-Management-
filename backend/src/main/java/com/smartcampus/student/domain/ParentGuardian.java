package com.smartcampus.student.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Parent or guardian contact model used for WhatsApp notification consent tracking.
 */
public class ParentGuardian {

    private final UUID id;
    private final String fullName;
    private final String mobileNumber;
    private boolean whatsappConsentGiven;

    public ParentGuardian(UUID id, String fullName, String mobileNumber, boolean whatsappConsentGiven) {
        this.id = Objects.requireNonNull(id, "Parent ID must not be null");
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Parent/guardian name must not be blank");
        }
        if (mobileNumber == null || !mobileNumber.trim().matches("^\\+?[0-9]{10,15}$")) {
            throw new IllegalArgumentException("Parent mobile number must contain 10 to 15 digits");
        }
        this.fullName = fullName.trim();
        this.mobileNumber = mobileNumber.trim();
        this.whatsappConsentGiven = whatsappConsentGiven;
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

    public void updateConsent(boolean consent) {
        this.whatsappConsentGiven = consent;
    }
}
