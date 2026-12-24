import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Phase 10 Java Learning Lab 7:
 * Bounded ExecutorService for concurrent notification worker simulation.
 */
public class ExecutorServiceNotificationLab {
    public static void main(String[] args) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        for (int i = 1; i <= 4; i++) {
            int taskId = i;
            pool.submit(() -> System.out.println("Worker processed outbox batch #" + taskId + " on " + Thread.currentThread().getName()));
        }
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
    }
}
