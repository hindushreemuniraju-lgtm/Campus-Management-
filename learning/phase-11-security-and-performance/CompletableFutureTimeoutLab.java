import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Phase 11 Lab 4: Bounded CompletableFuture timeout with graceful fallback. */
public class CompletableFutureTimeoutLab {
    public static void main(String[] args) {
        String res = CompletableFuture.supplyAsync(() -> "OCR_OK")
                .orTimeout(2, TimeUnit.SECONDS)
                .exceptionally(ex -> "OCR_TIMEOUT")
                .join();
        System.out.println("CompletableFuture result=" + res);
    }
}
