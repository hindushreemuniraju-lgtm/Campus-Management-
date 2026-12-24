import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * Phase 8 Java Learning Lab 6:
 * Demonstrates deterministic testing using injectable Clock.fixed.
 */
public class FixedClockTestingLab {
    static boolean isWithin24Hours(Instant submittedAt, Clock clock) {
        return clock.instant().isBefore(submittedAt.plus(Duration.ofHours(24)));
    }

    public static void main(String[] args) {
        Instant t0 = Instant.parse("2026-12-22T04:30:00Z");
        Clock before = Clock.fixed(t0.plus(Duration.ofHours(23)), ZoneId.of("UTC"));
        Clock exact = Clock.fixed(t0.plus(Duration.ofHours(24)), ZoneId.of("UTC"));
        System.out.println("T+23h allowed? " + isWithin24Hours(t0, before));
        System.out.println("T+24h allowed? " + isWithin24Hours(t0, exact));
    }
}
