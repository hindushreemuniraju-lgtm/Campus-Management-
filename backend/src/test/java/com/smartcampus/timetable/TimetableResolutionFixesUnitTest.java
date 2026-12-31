package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.service.importer.TimetableDatabaseMatcher;
import com.smartcampus.timetable.service.importer.TimetableDatabaseMatcher.PeriodTimingEvaluation;
import com.smartcampus.timetable.service.importer.TimetableTextParser;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TimetableResolutionFixesUnitTest {

    @Test
    void detectsAndFiltersPlaceholderFacultyLabels() {
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel(null)).isTrue();
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("")).isTrue();
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("(Missing Faculty)")).isTrue();
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("Missing Faculty")).isTrue();
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("No faculty listed (TUTORIAL)")).isTrue();
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("No faculty listed")).isTrue();
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("N/A")).isTrue();
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("TBD")).isTrue();

        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("Mrs. Ayesha Khanam")).isFalse();
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("KGJ")).isFalse();
        assertThat(TimetableTextParser.isPlaceholderFacultyLabel("KGM")).isFalse();

        assertThat(TimetableTextParser.splitFacultyTokens("(Missing Faculty)")).isEmpty();
        assertThat(TimetableTextParser.splitFacultyTokens("No faculty listed (Counseling)")).isEmpty();
        assertThat(TimetableTextParser.splitFacultyTokens("KGJ + No faculty listed + KGM"))
                .containsExactly("KGJ", "KGM");
    }

    @Test
    void multiPeriodLabSpanning0900To1050DoesNotSuggestExtendingP1() {
        PeriodConfigurationEntity p1 = new PeriodConfigurationEntity(
                UUID.randomUUID(), 1, "Period 1", LocalTime.of(9, 0), LocalTime.of(9, 55),
                PeriodType.TEACHING, 1, true);
        PeriodConfigurationEntity p2 = new PeriodConfigurationEntity(
                UUID.randomUUID(), 2, "Period 2", LocalTime.of(9, 55), LocalTime.of(10, 50),
                PeriodType.TEACHING, 2, true);

        // Case 1: Only P1 configured (P2 missing), lab declares span=2 (09:00-10:50)
        PeriodTimingEvaluation incompleteSpan2 = TimetableDatabaseMatcher.evaluatePeriodTiming(
                p1, LocalTime.of(9, 0), LocalTime.of(10, 50), 2, List.of(p1));
        assertThat(incompleteSpan2.timingMismatch()).isFalse();
        assertThat(incompleteSpan2.multiPeriodSpanIncomplete()).isTrue();
        assertThat(incompleteSpan2.suggestsMultiPeriodBlock()).isTrue();
        assertThat(incompleteSpan2.note()).contains("configure subsequent period").contains("Period 1");

        // Case 2: Only P1 configured (P2 missing), lab accidentally has span=1 (09:00-10:50)
        PeriodTimingEvaluation incompleteSpan1 = TimetableDatabaseMatcher.evaluatePeriodTiming(
                p1, LocalTime.of(9, 0), LocalTime.of(10, 50), 1, List.of(p1));
        assertThat(incompleteSpan1.timingMismatch()).isFalse();
        assertThat(incompleteSpan1.multiPeriodSpanIncomplete()).isTrue();
        assertThat(incompleteSpan1.suggestsMultiPeriodBlock()).isTrue();

        // Case 3: Both P1 and P2 configured, lab 09:00-10:50 (span=2) matches exactly
        PeriodTimingEvaluation exactSpan2 = TimetableDatabaseMatcher.evaluatePeriodTiming(
                p1, LocalTime.of(9, 0), LocalTime.of(10, 50), 2, List.of(p1, p2));
        assertThat(exactSpan2.timingMismatch()).isFalse();
        assertThat(exactSpan2.multiPeriodSpanIncomplete()).isFalse();
        assertThat(exactSpan2.expectedEnd()).isEqualTo(LocalTime.of(10, 50));

        // Case 4: Both P1 and P2 configured, lab 09:00-10:50 (span=1) recognized as P1..P2 block
        PeriodTimingEvaluation detectedSpan2 = TimetableDatabaseMatcher.evaluatePeriodTiming(
                p1, LocalTime.of(9, 0), LocalTime.of(10, 50), 1, List.of(p1, p2));
        assertThat(detectedSpan2.timingMismatch()).isFalse();
        assertThat(detectedSpan2.suggestsMultiPeriodBlock()).isTrue();
        assertThat(detectedSpan2.note()).contains("Period 1 to Period 2");

        // Case 5: Genuine single-period timing mismatch is still detected
        PeriodConfigurationEntity badP1 = new PeriodConfigurationEntity(
                UUID.randomUUID(), 1, "Period 1", LocalTime.of(3, 30), LocalTime.of(4, 30),
                PeriodType.TEACHING, 1, true);
        PeriodTimingEvaluation realMismatch = TimetableDatabaseMatcher.evaluatePeriodTiming(
                badP1, LocalTime.of(9, 0), LocalTime.of(9, 55), 1, List.of(badP1));
        assertThat(realMismatch.timingMismatch()).isTrue();
        assertThat(realMismatch.multiPeriodSpanIncomplete()).isFalse();
    }
}
