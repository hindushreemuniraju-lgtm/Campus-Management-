import java.time.DayOfWeek;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Phase 6 Java Learning Lab 5:
 * Demonstrates duplicate slot detection and formula-injection sanitization for CSV uploads.
 */
public class TimetableValidationLab {
    static boolean isFormula(String cell) {
        if (cell == null) return false;
        String t = cell.trim();
        return t.startsWith("=") || t.startsWith("+") || t.startsWith("-") || t.startsWith("@");
    }

    public static void main(String[] args) {
        List<String> slots = List.of(DayOfWeek.MONDAY + ":P1", DayOfWeek.MONDAY + ":P1", DayOfWeek.TUESDAY + ":P2");
        Set<String> seen = new HashSet<>();
        for (String s : slots) {
            if (!seen.add(s)) {
                System.out.println("Duplicate slot detected: " + s);
            }
        }
        System.out.println("Formula '=CMD()' rejected? " + isFormula("=CMD()"));
    }
}
