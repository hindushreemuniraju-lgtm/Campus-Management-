import java.util.concurrent.atomic.AtomicInteger;

/** Phase 11 Lab 10: Fixed-window rate limiter concept. */
public class RateLimitingAlgorithmLab {
    public static void main(String[] args) {
        int limit = 3;
        AtomicInteger count = new AtomicInteger();
        for (int i = 1; i <= 4; i++) {
            boolean allowed = count.incrementAndGet() <= limit;
            System.out.println("Attempt " + i + " allowed=" + allowed);
        }
    }
}
