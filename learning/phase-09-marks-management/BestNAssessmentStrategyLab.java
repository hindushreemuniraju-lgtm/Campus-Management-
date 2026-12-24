import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

/**
 * Phase 9 Java Learning Lab 5:
 * Strategy pattern for Best-N assessment selection (illustrative example only).
 */
public class BestNAssessmentStrategyLab {
    interface Strategy {
        BigDecimal compute(List<BigDecimal> scores);
    }

    public static void main(String[] args) {
        Strategy best2Of3 = scores -> scores.stream()
                .sorted(Comparator.reverseOrder())
                .limit(2)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);

        List<BigDecimal> iaScores = List.of(new BigDecimal("14"), new BigDecimal("25"), new BigDecimal("27"));
        System.out.println("Best-2 Average of " + iaScores + " = " + best2Of3.compute(iaScores));
    }
}
