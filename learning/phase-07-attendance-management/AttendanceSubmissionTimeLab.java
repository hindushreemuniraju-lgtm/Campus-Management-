import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Phase 7 Java Learning Lab 6:
 * Demonstrates immutable Instant originalSubmittedAt and 24-hour deadline calculation.
 */
public class AttendanceSubmissionTimeLab {
    public static void main(String[] args) {
        Clock clock = Clock.fixed(Instant.parse("2026-08-03T04:00:00Z"), ZoneId.of("UTC"));
        Instant submittedAt = clock.instant();
        Instant deadline = submittedAt.plus(Duration.ofHours(24));
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm z").withZone(ZoneId.of("Asia/Kolkata"));
        System.out.println("Submitted (IST): " + fmt.format(submittedAt));
        System.out.println("24h Lock  (IST): " + fmt.format(deadline));
    }
}
