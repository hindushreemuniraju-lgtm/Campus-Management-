import java.time.DayOfWeek;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Phase 6 Java Learning Lab 3:
 * Demonstrates EnumMap<DayOfWeek, List<String>> for weekly schedule lookup.
 */
public class WeeklyScheduleCollectionsLab {
    public static void main(String[] args) {
        Map<DayOfWeek, List<String>> weekly = new EnumMap<>(DayOfWeek.class);
        weekly.put(DayOfWeek.MONDAY, List.of("09:00 CS301 (C-301)", "10:00 CS302 (LAB-1)"));
        weekly.put(DayOfWeek.TUESDAY, List.of("09:00 CS303 (C-302)"));

        weekly.forEach((day, classes) -> System.out.println(day + " -> " + classes));
    }
}
