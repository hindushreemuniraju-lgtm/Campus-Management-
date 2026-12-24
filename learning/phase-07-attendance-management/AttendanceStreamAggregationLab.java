import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Phase 7 Java Learning Lab 4:
 * Demonstrates Stream Collectors.groupingBy and counting for subject-wise attendance.
 */
public class AttendanceStreamAggregationLab {
    record Record(String subject, boolean present) {}

    public static void main(String[] args) {
        List<Record> records = List.of(
                new Record("CS301", true),
                new Record("CS301", false),
                new Record("CS302", true),
                new Record("CS302", true)
        );
        Map<String, Long> presentBySubject = records.stream()
                .filter(Record::present)
                .collect(Collectors.groupingBy(Record::subject, Collectors.counting()));
        System.out.println("Present counts by subject: " + presentBySubject);
    }
}
