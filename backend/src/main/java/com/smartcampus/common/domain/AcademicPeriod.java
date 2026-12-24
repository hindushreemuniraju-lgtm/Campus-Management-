package com.smartcampus.common.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Immutable date range representing an academic period (year or semester window).
 */
public record AcademicPeriod(LocalDate startDate, LocalDate endDate) {

    public AcademicPeriod {
        Objects.requireNonNull(startDate, "Start date must not be null");
        Objects.requireNonNull(endDate, "End date must not be null");
        if (!endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("End date must be strictly after start date");
        }
    }

    public boolean contains(LocalDate date) {
        Objects.requireNonNull(date, "Date must not be null");
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }
}
