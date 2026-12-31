import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Self-hosted Java 21 concurrent HTTP load test runner for SmartCampus.
 * Measures actual RPS, P50, P95, P99, and error rate across concurrency tiers.
 */
public class SmartCampusLoadTest {

    public static void main(String[] args) throws Exception {
        String baseUrl = args.length > 0 ? args[0] : "http://localhost:8080/api/v1";
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        // Warm-up (10 requests)
        for (int i = 0; i < 10; i++) {
            client.send(HttpRequest.newBuilder(URI.create(baseUrl + "/health")).GET().build(),
                    HttpResponse.BodyHandlers.discarding());
        }

        for (int concurrency : new int[]{10, 25, 50}) {
            runTier(client, baseUrl, concurrency, 10);
        }
    }

    private static void runTier(HttpClient client, String baseUrl, int users, int iterationsPerUser) throws Exception {
        List<Long> latenciesMs = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        long tierStart = System.nanoTime();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>();
            for (int u = 0; u < users; u++) {
                futures.add(pool.submit(() -> {
                    for (int i = 0; i < iterationsPerUser; i++) {
                        String endpoint = (i % 2 == 0) ? "/health" : "/auth/csrf";
                        long reqStart = System.nanoTime();
                        try {
                            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + endpoint))
                                    .timeout(Duration.ofSeconds(5))
                                    .GET()
                                    .build();
                            HttpResponse<Void> res = client.send(req, HttpResponse.BodyHandlers.discarding());
                            long ms = (System.nanoTime() - reqStart) / 1_000_000;
                            latenciesMs.add(ms);
                            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                                success.incrementAndGet();
                            } else {
                                failed.incrementAndGet();
                            }
                            Thread.sleep(50);
                        } catch (Exception ex) {
                            failed.incrementAndGet();
                        }
                    }
                }));
            }
            for (Future<?> f : futures) {
                f.get();
            }
        }
        double elapsedSec = (System.nanoTime() - tierStart) / 1_000_000_000.0;
        Collections.sort(latenciesMs);
        long p50 = percentile(latenciesMs, 0.50);
        long p95 = percentile(latenciesMs, 0.95);
        long p99 = percentile(latenciesMs, 0.99);
        int total = success.get() + failed.get();
        double rps = total / Math.max(0.001, elapsedSec);
        double errPct = total == 0 ? 0.0 : (failed.get() * 100.0) / total;

        System.out.printf(
                "TIER users=%d total=%d ok=%d fail=%d errPct=%.2f%% rps=%.2f p50=%dms p95=%dms p99=%dms%n",
                users, total, success.get(), failed.get(), errPct, rps, p50, p95, p99
        );
    }

    private static long percentile(List<Long> sorted, double p) {
        if (sorted.isEmpty()) return 0;
        int idx = (int) Math.ceil(p * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(idx, sorted.size() - 1)));
    }
}
