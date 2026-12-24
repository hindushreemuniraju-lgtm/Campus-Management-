package com.smartcampus.common.domain;

import com.smartcampus.common.exception.InvalidAcademicEnrollmentException;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents an institutional academic year (e.g., 2026-27) with a validated date range.
 */
public class AcademicYear {

    private final UUID id;
    private final String label;
    private final AcademicPeriod period;
    private final boolean current;

    public AcademicYear(UUID id, String label, AcademicPeriod period, boolean current) {
        this.id = Objects.requireNonNull(id, "Academic year ID must not be null");
        if (label == null || label.trim().isEmpty()) {
            throw new InvalidAcademicEnrollmentException("Academic year label must not be blank");
        }
        this.label = label.trim();
        this.period = Objects.requireNonNull(period, "Academic period must not be null");
        this.current = current;
    }

    public UUID getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public AcademicPeriod getPeriod() {
        return period;
    }

    public boolean isCurrent() {
        return current;
    }
}
