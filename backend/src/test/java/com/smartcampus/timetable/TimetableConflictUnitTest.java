package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartcampus.timetable.service.TimetableConflictService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class TimetableConflictUnitTest {

    private final TimetableConflictService service = new TimetableConflictService(null, null);

    @Test
    void adjacentIntervalsDoNotOverlap() {
        assertThat(service.intervalsOverlap(
                LocalTime.of(9, 0), LocalTime.of(10, 0),
                LocalTime.of(10, 0), LocalTime.of(11, 0)
        )).isFalse();
    }

    @Test
    void overlappingIntervalsAreDetected() {
        assertThat(service.intervalsOverlap(
                LocalTime.of(9, 0), LocalTime.of(10, 30),
                LocalTime.of(10, 0), LocalTime.of(11, 0)
        )).isTrue();
    }

    @Test
    void recurringWeekdayOccurrenceChecksDateIntersection() {
        // 2026-08-03 is Monday, 2026-08-04 is Tuesday
        assertThat(service.hasOverlappingWeekdayOccurrence(
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 4),
                LocalDate.of(2026, 8, 3), LocalDate.of(2026, 8, 10),
                DayOfWeek.MONDAY
        )).isTrue();

        // Intersection is only Tuesday 2026-08-04 -> no Monday inside intersection
        assertThat(service.hasOverlappingWeekdayOccurrence(
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 4),
                LocalDate.of(2026, 8, 4), LocalDate.of(2026, 8, 10),
                DayOfWeek.MONDAY
        )).isFalse();
    }
}
