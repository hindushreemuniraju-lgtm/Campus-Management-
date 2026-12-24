package com.smartcampus.common.domain;

import java.util.Objects;

/**
 * Immutable Value Object representing a validated Student USN.
 * Normalizes input to trimmed uppercase.
 */
public record StudentUsn(String value) {

    public StudentUsn {
        Objects.requireNonNull(value, "USN must not be null");
        String normalized = value.trim().toUpperCase();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("USN must not be blank");
        }
        if (normalized.length() < 5 || normalized.length() > 20) {
            throw new IllegalArgumentException("USN length must be between 5 and 20 characters");
        }
        value = normalized;
    }

    @Override
    public String toString() {
        return value;
    }
}
