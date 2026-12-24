package com.smartcampus.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure Java utility for computing attendance percentages.
 * Excludes cancelled classes from eligible conducted classes and handles zero-class edge cases.
 */
public final class AttendanceCalculator {

    private AttendanceCalculator() {
    }

    /**
     * Computes attendance percentage rounded to 2 decimal places ({@link RoundingMode#HALF_UP}).
     *
     * @param presentClasses    number of classes attended (>= 0)
     * @param totalScheduled    total scheduled classes (>= 0)
     * @param cancelledClasses  cancelled or holiday classes excluded from eligibility (>= 0)
     * @return percentage between 0.00 and 100.00 (returns 0.00 when eligible conducted classes == 0)
     */
    public static BigDecimal calculatePercentage(
            int presentClasses,
            int totalScheduled,
            int cancelledClasses
    ) {
        if (presentClasses < 0 || totalScheduled < 0 || cancelledClasses < 0) {
            throw new IllegalArgumentException("Class counts cannot be negative");
        }
        if (cancelledClasses > totalScheduled) {
            throw new IllegalArgumentException("Cancelled classes cannot exceed total scheduled classes");
        }

        int eligibleConducted = totalScheduled - cancelledClasses;
        if (eligibleConducted == 0) {
            if (presentClasses > 0) {
                throw new IllegalArgumentException("Present classes cannot exceed eligible conducted classes");
            }
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (presentClasses > eligibleConducted) {
            throw new IllegalArgumentException("Present classes cannot exceed eligible conducted classes");
        }

        return BigDecimal.valueOf(presentClasses)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(eligibleConducted), 2, RoundingMode.HALF_UP);
    }

    public static boolean meetsMinimumThreshold(BigDecimal percentage, BigDecimal minimumRequired) {
        if (percentage == null || minimumRequired == null) {
            throw new IllegalArgumentException("Percentages must not be null");
        }
        return percentage.compareTo(minimumRequired) >= 0;
    }

    /**
     * Evaluates eligibility using exact underlying counts (present * 100 >= minimumRequired * eligibleConducted),
     * avoiding rounding artifacts such as 84.995% rounding to 85.00%.
     */
    public static boolean meetsMinimumThresholdExact(
            long presentClasses,
            long eligibleConductedClasses,
            BigDecimal minimumRequired
    ) {
        if (minimumRequired == null) {
            throw new IllegalArgumentException("Minimum required percentage must not be null");
        }
        if (presentClasses < 0 || eligibleConductedClasses < 0 || presentClasses > eligibleConductedClasses) {
            throw new IllegalArgumentException("Invalid attendance class counts");
        }
        if (eligibleConductedClasses == 0) {
            return false;
        }
        BigDecimal lhs = BigDecimal.valueOf(presentClasses).multiply(BigDecimal.valueOf(100));
        BigDecimal rhs = minimumRequired.multiply(BigDecimal.valueOf(eligibleConductedClasses));
        return lhs.compareTo(rhs) >= 0;
    }

    /**
     * Classifies attendance into SmartCampus UI recommendation bands using exact underlying counts.
     * Note: 85% is the VTU minimum requirement; 90%+ Safe and 85%-<90% Close to Minimum are UI recommendations.
     */
    public static AttendancePolicyBand classifyBandExact(
            long presentClasses,
            long eligibleConductedClasses,
            BigDecimal minimumRequired
    ) {
        if (eligibleConductedClasses == 0) {
            return AttendancePolicyBand.NO_ATTENDANCE_RECORDED;
        }
        if (!meetsMinimumThresholdExact(presentClasses, eligibleConductedClasses, minimumRequired)) {
            return AttendancePolicyBand.ATTENDANCE_SHORTAGE;
        }
        if (meetsMinimumThresholdExact(presentClasses, eligibleConductedClasses, new BigDecimal("90"))) {
            return AttendancePolicyBand.SAFE;
        }
        return AttendancePolicyBand.ELIGIBLE_CLOSE_TO_MINIMUM;
    }

    /**
     * Calculates the minimum additional consecutive classes a student must attend
     * to reach at least {@code minimumRequired}% (e.g., 85%). Returns null if not calculable (e.g., 0 conducted or 100% target).
     */
    public static Long calculateAdditionalClassesNeeded(
            long presentClasses,
            long eligibleConductedClasses,
            BigDecimal minimumRequired
    ) {
        if (minimumRequired == null) {
            throw new IllegalArgumentException("Minimum required percentage must not be null");
        }
        if (eligibleConductedClasses == 0) {
            return null;
        }
        if (meetsMinimumThresholdExact(presentClasses, eligibleConductedClasses, minimumRequired)) {
            return 0L;
        }
        BigDecimal hundred = BigDecimal.valueOf(100);
        if (minimumRequired.compareTo(hundred) >= 0) {
            return null;
        }
        BigDecimal numerator = minimumRequired.multiply(BigDecimal.valueOf(eligibleConductedClasses))
                .subtract(hundred.multiply(BigDecimal.valueOf(presentClasses)));
        BigDecimal denominator = hundred.subtract(minimumRequired);
        return numerator.divide(denominator, 0, RoundingMode.CEILING).longValueExact();
    }

    /**
     * Calculates the maximum number of future classes a student can miss while remaining at or above
     * {@code minimumRequired}% (e.g., 85%). Returns null when 0 classes have been conducted or target <= 0.
     */
    public static Long calculateSkippableClasses(
            long presentClasses,
            long eligibleConductedClasses,
            BigDecimal minimumRequired
    ) {
        if (minimumRequired == null) {
            throw new IllegalArgumentException("Minimum required percentage must not be null");
        }
        if (eligibleConductedClasses == 0 || minimumRequired.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        if (!meetsMinimumThresholdExact(presentClasses, eligibleConductedClasses, minimumRequired)) {
            return 0L;
        }
        BigDecimal hundred = BigDecimal.valueOf(100);
        BigDecimal numerator = hundred.multiply(BigDecimal.valueOf(presentClasses))
                .subtract(minimumRequired.multiply(BigDecimal.valueOf(eligibleConductedClasses)));
        return numerator.divide(minimumRequired, 0, RoundingMode.FLOOR).longValueExact();
    }

    public enum AttendancePolicyBand {
        NO_ATTENDANCE_RECORDED("No Attendance Recorded"),
        ATTENDANCE_SHORTAGE("Attendance Shortage"),
        ELIGIBLE_CLOSE_TO_MINIMUM("Eligible (Close to Minimum)"),
        SAFE("Safe");

        private final String label;

        AttendancePolicyBand(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }
}
