import java.util.concurrent.*;

/** Phase 11 Lab 1: Bounded ThreadPoolExecutor with CallerRunsPolicy backpressure. */
public class ThreadPoolAndBoundedExecutorLab {
    public static void main(String[] args) throws Exception {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2, 2, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(4),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
        try {
            for (int i = 1; i <= 6; i++) {
                final int id = i;
                pool.submit(() -> System.out.println("Processed OCR/Outbox task #" + id + " on " + Thread.currentThread().getName()));
            }
        } finally {
            pool.shutdown();
            pool.awaitTermination(5, TimeUnit.SECONDS);
        }
    }
}
