import java.time.Instant;

/**
 * Phase 10 Java Learning Lab 10:
 * Exponential backoff with cap for outbox retry scheduling.
 */
public class RetryAndBackoffLab {
    static long backoffSeconds(int attempt) {
        return Math.min(15L * (1L << Math.min(attempt - 1, 8)), 3600L);
    }

    public static void main(String[] args) {
        Instant now = Instant.parse("2026-12-23T10:00:00Z");
        for (int attempt = 1; attempt <= 4; attempt++) {
            long delay = backoffSeconds(attempt);
            System.out.println("Attempt " + attempt + " -> retry in " + delay + "s (" + now.plusSeconds(delay) + ")");
        }
    }
}
