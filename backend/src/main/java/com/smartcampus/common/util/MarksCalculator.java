package com.smartcampus.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure Java utility for internal test marks percentage calculations.
 * Distinguishes an absent student from a student who attended and scored zero.
 */
public final class MarksCalculator {

    private MarksCalculator() {
    }

    public static BigDecimal calculatePercentage(
            BigDecimal obtainedMarks,
            BigDecimal maximumMarks,
            boolean absent
    ) {
        if (maximumMarks == null || maximumMarks.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Maximum marks must be strictly greater than zero");
        }
        if (absent) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (obtainedMarks == null || obtainedMarks.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Obtained marks cannot be null or negative");
        }
        if (obtainedMarks.compareTo(maximumMarks) > 0) {
            throw new IllegalArgumentException("Obtained marks cannot exceed maximum marks");
        }

        return obtainedMarks
                .multiply(BigDecimal.valueOf(100))
                .divide(maximumMarks, 2, RoundingMode.HALF_UP);
    }

    /**
     * Scales raw marks to a configured converted maximum:
     * {@code convertedMarks = rawMarks * convertedMaximum / rawMaximum}.
     */
    public static BigDecimal scaleMarks(
            BigDecimal rawMarks,
            BigDecimal rawMaximum,
            BigDecimal convertedMaximum,
            int decimalScale
    ) {
        if (rawMaximum == null || rawMaximum.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Raw maximum marks must be strictly greater than zero");
        }
        if (convertedMaximum == null || convertedMaximum.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Converted maximum marks must be strictly greater than zero");
        }
        if (rawMarks == null || rawMarks.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Raw marks cannot be null or negative");
        }
        if (rawMarks.compareTo(rawMaximum) > 0) {
            throw new IllegalArgumentException("Raw marks cannot exceed raw maximum");
        }
        return rawMarks
                .multiply(convertedMaximum)
                .divide(rawMaximum, decimalScale, RoundingMode.HALF_UP);
    }
}
