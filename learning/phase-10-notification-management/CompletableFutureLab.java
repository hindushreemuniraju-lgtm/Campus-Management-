import java.util.concurrent.CompletableFuture;

/**
 * Phase 10 Java Learning Lab 8:
 * Asynchronous composition and exception handling with CompletableFuture.
 */
public class CompletableFutureLab {
    public static void main(String[] args) {
        String outcome = CompletableFuture.supplyAsync(() -> {
                    if (true) throw new RuntimeException("Simulated transient SMTP timeout");
                    return "ACCEPTED";
                })
                .exceptionally(ex -> "RETRY_SCHEDULED (" + ex.getCause().getMessage() + ")")
                .join();
        System.out.println("Async delivery outcome: " + outcome);
    }
}
