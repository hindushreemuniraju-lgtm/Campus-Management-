package com.smartcampus.common.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartcampus.common.util.AttendanceCalculator.AttendancePolicyBand;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AcademicCalculatorsTest {

    @Test
    void calculatesAttendanceExcludingCancelledClasses() {
        BigDecimal pct = AttendanceCalculator.calculatePercentage(38, 45, 5);
        assertThat(pct).isEqualByComparingTo("95.00");
        assertThat(AttendanceCalculator.meetsMinimumThresholdExact(38, 40, new BigDecimal("85"))).isTrue();
        assertThat(AttendanceCalculator.classifyBandExact(38, 40, new BigDecimal("85")))
                .isEqualTo(AttendancePolicyBand.SAFE);
    }

    @Test
    void enforcesVtu85PercentUsingExactUnderlyingValuesNotRoundedDisplay() {
        BigDecimal vtuMin = new BigDecimal("85");

        // Exactly 85.00% (17/20) satisfies the minimum and falls in the 85%-<90% amber band
        assertThat(AttendanceCalculator.meetsMinimumThresholdExact(17, 20, vtuMin)).isTrue();
        assertThat(AttendanceCalculator.classifyBandExact(17, 20, vtuMin))
                .isEqualTo(AttendancePolicyBand.ELIGIBLE_CLOSE_TO_MINIMUM);

        // 16999 / 20000 = 84.995%, which rounds to 85.00% for display, MUST fail exact 85% check
        BigDecimal roundedDisplay = AttendanceCalculator.calculatePercentage(16999, 20000, 0);
        assertThat(roundedDisplay).isEqualByComparingTo("85.00");
        assertThat(AttendanceCalculator.meetsMinimumThresholdExact(16999, 20000, vtuMin)).isFalse();
        assertThat(AttendanceCalculator.classifyBandExact(16999, 20000, vtuMin))
                .isEqualTo(AttendancePolicyBand.ATTENDANCE_SHORTAGE);
    }

    @Test
    void calculatesRecoveryAndSkippableClassesAndHandlesZeroConducted() {
        BigDecimal vtuMin = new BigDecimal("85");

        // Zero conducted classes -> No Attendance Recorded, recovery not calculable
        assertThat(AttendanceCalculator.classifyBandExact(0, 0, vtuMin))
                .isEqualTo(AttendancePolicyBand.NO_ATTENDANCE_RECORDED);
        assertThat(AttendanceCalculator.calculateAdditionalClassesNeeded(0, 0, vtuMin)).isNull();
        assertThat(AttendanceCalculator.calculateSkippableClasses(0, 0, vtuMin)).isNull();

        // 16/20 (80%): needs ceil((85*20 - 100*16) / 15) = ceil(100/15) = 7 -> 23/27 = 85.19%
        assertThat(AttendanceCalculator.calculateAdditionalClassesNeeded(16, 20, vtuMin)).isEqualTo(7L);
        assertThat(AttendanceCalculator.calculateSkippableClasses(16, 20, vtuMin)).isEqualTo(0L);

        // 17/20 (85%): needs 0, can skip 0
        assertThat(AttendanceCalculator.calculateAdditionalClassesNeeded(17, 20, vtuMin)).isEqualTo(0L);
        assertThat(AttendanceCalculator.calculateSkippableClasses(17, 20, vtuMin)).isEqualTo(0L);

        // 19/20 (95%): needs 0, can skip floor((1900 - 1700)/85) = 2 -> 19/22 = 86.36%
        assertThat(AttendanceCalculator.calculateAdditionalClassesNeeded(19, 20, vtuMin)).isEqualTo(0L);
        assertThat(AttendanceCalculator.calculateSkippableClasses(19, 20, vtuMin)).isEqualTo(2L);
    }

    @Test
    void returnsZeroAttendanceWhenNoEligibleClassesConducted() {
        BigDecimal pct = AttendanceCalculator.calculatePercentage(0, 3, 3);
        assertThat(pct).isEqualByComparingTo("0.00");
    }

    @Test
    void rejectsInvalidAttendanceInputs() {
        assertThatThrownBy(() -> AttendanceCalculator.calculatePercentage(-1, 10, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AttendanceCalculator.calculatePercentage(11, 10, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void calculatesMarksAndHandlesAbsentSeparatelyFromZero() {
        assertThat(MarksCalculator.calculatePercentage(new BigDecimal("24"), new BigDecimal("30"), false))
                .isEqualByComparingTo("80.00");
        assertThat(MarksCalculator.calculatePercentage(BigDecimal.ZERO, new BigDecimal("30"), false))
                .isEqualByComparingTo("0.00");
        assertThat(MarksCalculator.calculatePercentage(null, new BigDecimal("30"), true))
                .isEqualByComparingTo("0.00");

        assertThatThrownBy(() -> MarksCalculator.calculatePercentage(new BigDecimal("31"), new BigDecimal("30"), false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MarksCalculator.calculatePercentage(new BigDecimal("10"), BigDecimal.ZERO, false))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
