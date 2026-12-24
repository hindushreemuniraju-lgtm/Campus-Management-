import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Phase 7 Java Learning Lab 3:
 * Demonstrates Map<String, String> roster state preservation across filtered views.
 */
public class AttendanceCollectionsLab {
    public static void main(String[] args) {
        List<String> roster = new ArrayList<>(List.of("1XX26CS001", "1XX26CS002", "1XX26CS003"));
        Map<String, String> marks = new HashMap<>();
        marks.put("1XX26CS001", "PRESENT");
        marks.put("1XX26CS002", "ABSENT");
        marks.put("1XX26CS003", "PRESENT");

        System.out.println("Full roster size: " + roster.size() + " | Marked count: " + marks.size());
        System.out.println("Filtered search '002': " + marks.get("1XX26CS002"));
    }
}
