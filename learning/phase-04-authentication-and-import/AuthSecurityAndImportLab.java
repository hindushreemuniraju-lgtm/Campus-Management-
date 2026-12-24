import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Learning Objective: SecureRandom token generation, SHA-256 digests, HashSet duplicate
 * detection, HashMap lookups, and bounded ExecutorService concurrency.
 *
 * Run: java learning/phase-04-authentication-and-import/AuthSecurityAndImportLab.java
 */
public class AuthSecurityAndImportLab {

    public static void main(String[] args) throws Exception {
        // 1. SecureRandom + SHA-256 token digest
        byte[] rawBytes = new byte[32];
        new SecureRandom().nextBytes(rawBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(rawBytes);
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        String digest = HexFormat.of().formatHex(sha256.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        System.out.println("Token digest length (hex chars): " + digest.length());

        // 2. HashSet duplicate USN detection + HashMap lookup
        List<String> incomingUsns = List.of(" 1xx26cs001 ", "1XX26CS002", "1XX26CS001");
        Set<String> seen = new HashSet<>();
        Map<String, String> deptMap = new HashMap<>();
        deptMap.put("CSE", "Computer Science");

        for (String raw : incomingUsns) {
            String normalized = raw.trim().toUpperCase();
            if (!seen.add(normalized)) {
                System.out.println("Duplicate USN detected: " + normalized);
            }
        }
        System.out.println("Lookup CSE: " + deptMap.get("CSE"));

        // 3. Bounded ExecutorService (never spawn unbounded threads per row)
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Callable<String>> tasks = List.of(
                    () -> "Validated chunk 1 on " + Thread.currentThread().getName(),
                    () -> "Validated chunk 2 on " + Thread.currentThread().getName()
            );
            for (Future<String> f : pool.invokeAll(tasks)) {
                System.out.println(f.get());
            }
        } finally {
            pool.shutdown();
        }
    }
}
