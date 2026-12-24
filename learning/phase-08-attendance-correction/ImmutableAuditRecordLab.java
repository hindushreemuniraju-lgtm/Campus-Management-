import java.time.Instant;
import java.util.UUID;

/**
 * Phase 8 Java Learning Lab 4:
 * Demonstrates immutable Java record for append-only correction audit logs.
 */
public class ImmutableAuditRecordLab {
    public record CorrectionAudit(
            UUID auditId,
            String usn,
            String previousStatus,
            String newStatus,
            Instant originalSubmittedAt,
            Instant correctedAt,
            String reason
    ) {}

    public static void main(String[] args) {
        CorrectionAudit audit = new CorrectionAudit(
                UUID.randomUUID(), "1XX26CS001", "ABSENT", "PRESENT",
                Instant.parse("2026-12-22T04:30:00Z"),
                Instant.parse("2026-12-22T06:00:00Z"),
                "Student seated in back row"
        );
        System.out.println(audit);
    }
}
