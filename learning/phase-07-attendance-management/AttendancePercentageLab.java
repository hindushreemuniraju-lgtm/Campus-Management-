import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Phase 7 Java Learning Lab 2:
 * Demonstrates BigDecimal attendance percentage calculation, division-by-zero handling,
 * VTU 85% exact eligibility checking, UI bands, and recovery/margin calculation.
 */
public class AttendancePercentageLab {
    private static final BigDecimal VTU_MIN = new BigDecimal("85");

    static BigDecimal percentage(int present, int total) {
        if (total == 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return BigDecimal.valueOf(present)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    static boolean meetsVtuMinimumExact(int present, int total) {
        if (total == 0) return false;
        return BigDecimal.valueOf(present).multiply(BigDecimal.valueOf(100))
                .compareTo(VTU_MIN.multiply(BigDecimal.valueOf(total))) >= 0;
    }

    static String classifyBand(int present, int total) {
        if (total == 0) return "No Attendance Recorded";
        if (!meetsVtuMinimumExact(present, total)) return "Attendance Shortage";
        if (present * 100L >= 90L * total) return "Safe";
        return "Eligible (Close to Minimum)";
    }

    static long additionalNeededFor85(int present, int total) {
        if (total == 0 || meetsVtuMinimumExact(present, total)) return 0;
        BigDecimal num = VTU_MIN.multiply(BigDecimal.valueOf(total))
                .subtract(BigDecimal.valueOf(present).multiply(BigDecimal.valueOf(100)));
        return num.divide(BigDecimal.valueOf(15), 0, RoundingMode.CEILING).longValueExact();
    }

    public static void main(String[] args) {
        System.out.println("0/0 -> " + classifyBand(0, 0));
        System.out.println("17/20 -> " + percentage(17, 20) + "% | " + classifyBand(17, 20));
        System.out.println("16/20 -> " + percentage(16, 20) + "% | " + classifyBand(16, 20)
                + " | Need " + additionalNeededFor85(16, 20) + " consecutive");
        System.out.println("18/20 -> " + percentage(18, 20) + "% | " + classifyBand(18, 20));
    }
}
