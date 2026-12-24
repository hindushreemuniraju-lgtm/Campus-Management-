package com.smartcampus.common.domain;

import java.util.Objects;

/**
 * Immutable Value Object for a Department code (e.g., CSE, ECE).
 */
public record DepartmentCode(String value) {

    public DepartmentCode {
        Objects.requireNonNull(value, "Department code must not be null");
        String normalized = value.trim().toUpperCase();
        if (!normalized.matches("^[A-Z0-9]{2,10}$")) {
            throw new IllegalArgumentException("Department code must be 2-10 alphanumeric characters");
        }
        value = normalized;
    }

    @Override
    public String toString() {
        return value;
    }
}
