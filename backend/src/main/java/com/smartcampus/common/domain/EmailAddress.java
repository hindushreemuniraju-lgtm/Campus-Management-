package com.smartcampus.common.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable Value Object for a validated email address.
 * Masks the local part in {@link #toString()} to avoid accidental PII leaks in logs.
 */
public record EmailAddress(String value) {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public EmailAddress {
        Objects.requireNonNull(value, "Email address must not be null");
        String normalized = value.trim().toLowerCase();
        if (!EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid email address format");
        }
        value = normalized;
    }

    @Override
    public String toString() {
        int atIndex = value.indexOf('@');
        if (atIndex <= 1) {
            return "***" + value.substring(atIndex);
        }
        return value.charAt(0) + "***" + value.substring(atIndex);
    }
}
