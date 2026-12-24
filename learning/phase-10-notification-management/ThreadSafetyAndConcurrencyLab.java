import java.util.concurrent.atomic.AtomicInteger;

/**
 * Phase 10 Java Learning Lab 9:
 * Thread-safe counters and compareAndSet claim semantics.
 */
public class ThreadSafetyAndConcurrencyLab {
    public static void main(String[] args) {
        AtomicInteger claimed = new AtomicInteger(0);
        boolean workerA = claimed.compareAndSet(0, 1);
        boolean workerB = claimed.compareAndSet(0, 1);
        System.out.println("Worker A claimed: " + workerA + " | Worker B claimed: " + workerB);
    }
}
