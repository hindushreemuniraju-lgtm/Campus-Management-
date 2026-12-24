import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Phase 6.1 Learning Lab 4: Bounded Async ExecutorService for OCR Import Jobs.
 */
public class AsyncExecutorImportDemo {
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<String> job = pool.submit(() -> {
                Thread.sleep(50);
                return "JOB_STATUS=REVIEW_REQUIRED (3 entries extracted)";
            });
            System.out.println("Async Worker Result: " + job.get(5, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }
}
