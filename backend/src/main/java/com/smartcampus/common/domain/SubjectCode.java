package com.smartcampus.common.domain;

import java.util.Objects;

/**
 * Immutable Value Object for a Subject code (e.g., CS301).
 */
public record SubjectCode(String value) {

    public SubjectCode {
        Objects.requireNonNull(value, "Subject code must not be null");
        String normalized = value.trim().toUpperCase();
        if (!normalized.matches("^[A-Z0-9]{3,12}$")) {
            throw new IllegalArgumentException("Subject code must be 3-12 alphanumeric characters");
        }
        value = normalized;
    }

    @Override
    public String toString() {
        return value;
    }
}
