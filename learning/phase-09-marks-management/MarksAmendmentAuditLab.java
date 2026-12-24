import java.math.BigDecimal;
import java.time.Instant;

/**
 * Phase 9 Java Learning Lab 8:
 * Immutable append-only marks amendment audit record.
 */
public class MarksAmendmentAuditLab {
    public record AmendmentRecord(
            String usn,
            BigDecimal previousMarks,
            BigDecimal newMarks,
            String reason,
            String amendedBy,
            Instant amendedAt
    ) {}

    public static void main(String[] args) {
        AmendmentRecord rec = new AmendmentRecord(
                "1XX26CS001", new BigDecimal("24.00"), new BigDecimal("26.00"),
                "Re-totaled section B", "FAC01", Instant.now());
        System.out.println("Audit Record: " + rec);
    }
}
