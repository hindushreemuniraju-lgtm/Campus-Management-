import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Phase 8 Java Learning Lab 2:
 * Demonstrates why isBefore (exclusive) is required at T + 24h.
 */
public class DeadlineBoundaryLab {
    public static void main(String[] args) {
        Instant submittedAt = Instant.parse("2026-12-22T04:30:00Z"); // 10:00 AM IST
        Instant deadline = submittedAt.plus(Duration.ofHours(24));
        Instant oneSecBefore = deadline.minusSeconds(1);
        DateTimeFormatter ist = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss z").withZone(ZoneId.of("Asia/Kolkata"));

        System.out.println("Deadline (IST): " + ist.format(deadline));
        System.out.println("At 09:59:59 IST allowed? " + oneSecBefore.isBefore(deadline));
        System.out.println("At 10:00:00 IST allowed? " + deadline.isBefore(deadline));
    }
}
