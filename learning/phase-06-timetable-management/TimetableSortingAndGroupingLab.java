import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Phase 6 Java Learning Lab 4:
 * Demonstrates Comparator chaining and Stream Collectors.groupingBy on timetable entries.
 */
public class TimetableSortingAndGroupingLab {
    record Slot(DayOfWeek day, LocalTime start, String subjectCode) {}

    public static void main(String[] args) {
        List<Slot> slots = List.of(
                new Slot(DayOfWeek.TUESDAY, LocalTime.of(10, 0), "CS302"),
                new Slot(DayOfWeek.MONDAY, LocalTime.of(11, 15), "CS303"),
                new Slot(DayOfWeek.MONDAY, LocalTime.of(9, 0), "CS301")
        );

        List<Slot> sorted = slots.stream()
                .sorted(Comparator.comparing(Slot::day).thenComparing(Slot::start))
                .toList();

        Map<DayOfWeek, Long> counts = sorted.stream()
                .collect(Collectors.groupingBy(Slot::day, Collectors.counting()));

        System.out.println("Sorted: " + sorted);
        System.out.println("Classes per day: " + counts);
    }
}
