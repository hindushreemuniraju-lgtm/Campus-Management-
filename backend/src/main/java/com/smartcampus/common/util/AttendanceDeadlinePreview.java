package com.smartcampus.common.util;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java Date/Time utility demonstrating how the strict 24-hour
 * attendance correction deadline is evaluated using an injectable {@link Clock}.
 * <p>
 * Storage uses UTC {@link Instant}; display uses {@code Asia/Kolkata}.
 */
public final class AttendanceDeadlinePreview {

    public static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Kolkata");
    public static final Duration CORRECTION_WINDOW = Duration.ofHours(24);
    private static final DateTimeFormatter DISPLAY_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy, hh:mm a", Locale.US);

    private AttendanceDeadlinePreview() {
    }

    public static Instant computeLockInstant(Instant submittedAtUtc) {
        Objects.requireNonNull(submittedAtUtc, "Submission timestamp must not be null");
        return submittedAtUtc.plus(CORRECTION_WINDOW);
    }

    /**
     * Corrections are allowed strictly BEFORE 24 hours have elapsed.
     * At exactly {@code submittedAt + 24h}, the record is permanently locked.
     */
    public static boolean isCorrectionAllowed(Instant submittedAtUtc, Clock clock) {
        Objects.requireNonNull(clock, "Clock must not be null");
        Instant lockInstant = computeLockInstant(submittedAtUtc);
        return clock.instant().isBefore(lockInstant);
    }

    public static String formatDeadlineIst(Instant submittedAtUtc) {
        ZonedDateTime ist = computeLockInstant(submittedAtUtc).atZone(DISPLAY_ZONE);
        return ist.format(DISPLAY_FORMAT);
    }
}
