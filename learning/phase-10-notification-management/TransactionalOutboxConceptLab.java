import java.util.ArrayList;
import java.util.List;

/**
 * Phase 10 Java Learning Lab 12:
 * Conceptual simulation of the Transactional Outbox Pattern (rollback vs commit).
 */
public class TransactionalOutboxConceptLab {
    public static void main(String[] args) {
        List<String> committedOutbox = new ArrayList<>();
        try {
            List<String> txOutbox = new ArrayList<>();
            txOutbox.add("ATT_ABSENT:1XX26CS001");
            throw new IllegalStateException("Simulated DB constraint failure before commit");
        } catch (IllegalStateException ex) {
            System.out.println("Transaction rolled back -> outbox size=" + committedOutbox.size());
        }
    }
}
