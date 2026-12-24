package com.smartcampus.common.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Abstract base class representing common personal identity attributes.
 * Authentication credentials (passwords, tokens) are intentionally excluded
 * from domain person models to maintain strict security separation.
 */
public abstract class Person {

    private final UUID id;
    private String firstName;
    private String lastName;
    private EmailAddress email;
    private String mobileNumber;

    protected Person(UUID id, String firstName, String lastName, EmailAddress email, String mobileNumber) {
        this.id = Objects.requireNonNull(id, "Internal ID must not be null");
        this.firstName = requireValidName(firstName, "First name");
        this.lastName = requireValidName(lastName, "Last name");
        this.email = Objects.requireNonNull(email, "Email must not be null");
        this.mobileNumber = requireValidMobile(mobileNumber);
    }

    protected static String requireValidName(String raw, String fieldName) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 80) {
            throw new IllegalArgumentException(fieldName + " must not exceed 80 characters");
        }
        return trimmed;
    }

    protected static String requireValidMobile(String raw) {
        if (raw == null || !raw.trim().matches("^\\+?[0-9]{10,15}$")) {
            throw new IllegalArgumentException("Mobile number must contain 10 to 15 digits");
        }
        return raw.trim();
    }

    public UUID getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getFullName() {
        return firstName + " " + lastName;
    }

    public EmailAddress getEmail() {
        return email;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void updateContact(EmailAddress newEmail, String newMobileNumber) {
        this.email = Objects.requireNonNull(newEmail, "Email must not be null");
        this.mobileNumber = requireValidMobile(newMobileNumber);
    }

    public abstract UserRole getRole();

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Person other)) return false;
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
