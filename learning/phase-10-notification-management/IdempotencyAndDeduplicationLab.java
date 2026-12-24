import java.util.HashSet;
import java.util.Set;

/**
 * Phase 10 Java Learning Lab 11:
 * Idempotency and deduplication keys preventing duplicate notifications.
 */
public class IdempotencyAndDeduplicationLab {
    public static void main(String[] args) {
        Set<String> outboxKeys = new HashSet<>();
        String key = "ATT_ABSENT_WA:rec-101:parent-5";
        System.out.println("First enqueue accepted? " + outboxKeys.add(key));
        System.out.println("Duplicate enqueue accepted? " + outboxKeys.add(key));
    }
}
