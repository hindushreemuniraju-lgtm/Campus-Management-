package com.smartcampus.common.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class AttendanceDeadlinePreviewTest {

    @Test
    void enforcesStrict24HourBoundaryUsingFixedClock() {
        Instant submittedUtc = Instant.parse("2026-12-22T05:00:00Z"); // 10:30 AM IST

        Clock oneSecondBefore = Clock.fixed(submittedUtc.plus(Duration.ofHours(24)).minusSeconds(1), ZoneOffset.UTC);
        Clock exactDeadline = Clock.fixed(submittedUtc.plus(Duration.ofHours(24)), ZoneOffset.UTC);

        assertThat(AttendanceDeadlinePreview.isCorrectionAllowed(submittedUtc, oneSecondBefore)).isTrue();
        assertThat(AttendanceDeadlinePreview.isCorrectionAllowed(submittedUtc, exactDeadline)).isFalse();
        assertThat(AttendanceDeadlinePreview.formatDeadlineIst(submittedUtc))
                .isEqualTo("23-12-2026, 10:30 AM");
    }
}
