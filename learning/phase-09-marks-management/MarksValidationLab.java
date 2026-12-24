import java.math.BigDecimal;

/**
 * Phase 9 Java Learning Lab 3:
 * Numerical boundary validation and distinguishing ABSENT vs ZERO vs UNMARKED.
 */
public class MarksValidationLab {
    enum Status { UNMARKED, SCORED, ABSENT }

    static void validate(Status status, BigDecimal marks, BigDecimal max) {
        if (status == Status.SCORED) {
            if (marks == null || marks.compareTo(BigDecimal.ZERO) < 0 || marks.compareTo(max) > 0) {
                throw new IllegalArgumentException("Marks out of range [0, " + max + "]");
            }
        } else if (marks != null) {
            throw new IllegalArgumentException("Numeric marks must be null when status is " + status);
        }
    }

    public static void main(String[] args) {
        validate(Status.SCORED, BigDecimal.ZERO, new BigDecimal("30"));
        validate(Status.ABSENT, null, new BigDecimal("30"));
        System.out.println("Valid zero & absent states verified.");
        try {
            validate(Status.ABSENT, new BigDecimal("5"), new BigDecimal("30"));
        } catch (IllegalArgumentException ex) {
            System.out.println("Caught invalid absent-with-marks: " + ex.getMessage());
        }
    }
}
