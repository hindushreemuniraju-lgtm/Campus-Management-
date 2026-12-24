import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Phase 8 Java Learning Lab 5:
 * Simulates two concurrent threads racing to approve the same attendance correction.
 */
public class ConcurrentCorrectionLab {
    public static void main(String[] args) throws InterruptedException {
        AtomicBoolean alreadyCorrected = new AtomicBoolean(false);
        Runnable worker = () -> {
            boolean won = alreadyCorrected.compareAndSet(false, true);
            System.out.println(Thread.currentThread().getName() + " won lock? " + won);
        };
        Thread t1 = new Thread(worker, "Approval-Thread-1");
        Thread t2 = new Thread(worker, "Approval-Thread-2");
        t1.start();
        t2.start();
        t1.join();
        t2.join();
    }
}
