package com.smartcampus.common.domain;

import java.util.Objects;

/**
 * Immutable Value Object representing a Faculty ID.
 */
public record FacultyId(String value) {

    public FacultyId {
        Objects.requireNonNull(value, "Faculty ID must not be null");
        String normalized = value.trim().toUpperCase();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Faculty ID must not be blank");
        }
        value = normalized;
    }

    @Override
    public String toString() {
        return value;
    }
}
