import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Phase 11 Lab 3: Thread-safe rate-limiter counters with ConcurrentHashMap. */
public class ConcurrentCollectionsLab {
    public static void main(String[] args) {
        ConcurrentHashMap<String, AtomicInteger> attempts = new ConcurrentHashMap<>();
        attempts.computeIfAbsent("login:ip:127.0.0.1", k -> new AtomicInteger(0)).incrementAndGet();
        attempts.computeIfAbsent("login:ip:127.0.0.1", k -> new AtomicInteger(0)).incrementAndGet();
        System.out.println("Tracked attempts=" + attempts.get("login:ip:127.0.0.1").get());
    }
}
