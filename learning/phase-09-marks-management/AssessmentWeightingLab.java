import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Phase 9 Java Learning Lab 2:
 * Weighted assessment sum using Java records and BigDecimal.
 * Illustrative example only, not a universal VTU regulation.
 */
public class AssessmentWeightingLab {
    record ComponentScore(String code, BigDecimal raw, BigDecimal maxRaw, BigDecimal weightPct) {}

    public static void main(String[] args) {
        List<ComponentScore> scores = List.of(
                new ComponentScore("IA1", new BigDecimal("24"), new BigDecimal("30"), new BigDecimal("60")),
                new ComponentScore("ASG", new BigDecimal("18"), new BigDecimal("20"), new BigDecimal("40"))
        );

        BigDecimal weightedPct = BigDecimal.ZERO;
        for (ComponentScore s : scores) {
            BigDecimal ratio = s.raw().divide(s.maxRaw(), 6, RoundingMode.HALF_UP);
            weightedPct = weightedPct.add(ratio.multiply(s.weightPct()));
        }
        BigDecimal finalOutOf50 = weightedPct.multiply(new BigDecimal("50"))
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        System.out.println("Weighted Internal Marks (out of 50): " + finalOutOf50);
    }
}
