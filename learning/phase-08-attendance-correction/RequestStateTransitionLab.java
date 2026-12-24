/**
 * Phase 8 Java Learning Lab 3:
 * Demonstrates valid CorrectionRequestStatus state transitions.
 */
public class RequestStateTransitionLab {
    enum Status { PENDING, APPROVED, REJECTED, EXPIRED }

    static Status transition(Status current, String action) {
        if (current != Status.PENDING) {
            throw new IllegalStateException("Terminal status " + current + " cannot transition");
        }
        return switch (action) {
            case "APPROVE" -> Status.APPROVED;
            case "REJECT" -> Status.REJECTED;
            case "EXPIRE" -> Status.EXPIRED;
            default -> throw new IllegalArgumentException("Unknown action: " + action);
        };
    }

    public static void main(String[] args) {
        Status s = transition(Status.PENDING, "APPROVE");
        System.out.println("PENDING -> APPROVE = " + s);
    }
}
