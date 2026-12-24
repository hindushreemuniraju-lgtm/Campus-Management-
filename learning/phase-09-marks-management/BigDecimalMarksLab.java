import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Phase 9 Java Learning Lab 1:
 * BigDecimal arithmetic and explicit RoundingMode for academic marks scaling.
 * Illustrative example only, not a universal VTU regulation.
 */
public class BigDecimalMarksLab {
    public static void main(String[] args) {
        BigDecimal rawMarks = new BigDecimal("26.50");
        BigDecimal rawMax = new BigDecimal("30.00");
        BigDecimal convertedMax = new BigDecimal("20.00");

        BigDecimal scaled = rawMarks.multiply(convertedMax).divide(rawMax, 2, RoundingMode.HALF_UP);
        System.out.println("Scaled Marks (" + rawMarks + "/" + rawMax + " -> /" + convertedMax + "): " + scaled);
    }
}
