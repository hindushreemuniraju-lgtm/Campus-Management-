import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Phase 9 Java Learning Lab 6:
 * Preserving gradebook draft selections across search filters using Map.
 */
public class GradebookCollectionsLab {
    public static void main(String[] args) {
        Map<String, String> draftMarks = new LinkedHashMap<>();
        draftMarks.put("1XX26CS001", "27");
        draftMarks.put("1XX26CS002", "ABSENT");
        draftMarks.put("1XX26CS003", "21");

        draftMarks.entrySet().stream()
                .filter(e -> e.getKey().endsWith("002"))
                .forEach(e -> System.out.println("Filtered view: " + e.getKey() + " -> " + e.getValue()));
        System.out.println("Total preserved entries: " + draftMarks.size());
    }
}
