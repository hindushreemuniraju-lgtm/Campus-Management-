package com.smartcampus.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartcampus.common.util.AttendanceDeadlinePreview;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class Phase8DeadlineBoundaryUnitTest {

    // 2026-12-22 10:00:00 AM IST == 2026-12-22T04:30:00Z
    private static final Instant T = Instant.parse("2026-12-22T04:30:00Z");

    @Test
    void enforcesExact24HourBoundaryDeterministically() {
        assertThat(AttendanceDeadlinePreview.isCorrectionAllowed(T, Clock.fixed(T.plus(Duration.ofHours(23)), ZoneId.of("UTC")))).isTrue();
        assertThat(AttendanceDeadlinePreview.isCorrectionAllowed(T, Clock.fixed(T.plus(Duration.ofHours(23).plusMinutes(59).plusSeconds(59)), ZoneId.of("UTC")))).isTrue();
        assertThat(AttendanceDeadlinePreview.isCorrectionAllowed(T, Clock.fixed(T.plus(Duration.ofHours(24)).minusNanos(1000), ZoneId.of("UTC")))).isTrue();

        // Exactly T + 24h -> DENIED
        assertThat(AttendanceDeadlinePreview.isCorrectionAllowed(T, Clock.fixed(T.plus(Duration.ofHours(24)), ZoneId.of("UTC")))).isFalse();
        assertThat(AttendanceDeadlinePreview.isCorrectionAllowed(T, Clock.fixed(T.plus(Duration.ofHours(24)).plusNanos(1000), ZoneId.of("UTC")))).isFalse();
        assertThat(AttendanceDeadlinePreview.isCorrectionAllowed(T, Clock.fixed(T.plus(Duration.ofHours(25)), ZoneId.of("UTC")))).isFalse();
        assertThat(AttendanceDeadlinePreview.isCorrectionAllowed(T, Clock.fixed(T.plus(Duration.ofDays(7)), ZoneId.of("UTC")))).isFalse();
    }

    @Test
    void formatsDeadlineInAsiaKolkataWithoutChangingEligibility() {
        assertThat(AttendanceDeadlinePreview.formatDeadlineIst(T)).isEqualTo("23-12-2026, 10:00 AM");
    }
}
