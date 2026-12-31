import java.util.HashSet;
import java.util.Set;

/** Phase 11 Lab 12: Idempotency deduplication key enforcement. */
public class IdempotentOperationLab {
    public static void main(String[] args) {
        Set<String> processedKeys = new HashSet<>();
        String key = "ATT_ABSENT:session-1:student-1";
        System.out.println("First delivery accepted=" + processedKeys.add(key));
        System.out.println("Duplicate delivery accepted=" + processedKeys.add(key));
    }
}
