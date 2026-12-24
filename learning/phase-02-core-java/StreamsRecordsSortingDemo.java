import java.util.*;

/**
 * Learning Objective: Enums, Java Records, equals()/hashCode(), Streams, Lambdas, and Sorting.
 * Run: java learning/phase-02-core-java/StreamsRecordsSortingDemo.java
 * Expected Output:
 *   Active CSE Students: [Ananya Sharma, Rahul Kumar]
 * SmartCampus Connection: Filtering active students and sorting rosters by name.
 * Practice Exercise: Count how many students are in ECE using stream().filter(...).count().
 */
public class StreamsRecordsSortingDemo {
    enum Status { ACTIVE, ON_LEAVE }
    record StudentRow(String usn, String name, String dept, Status status) {}

    public static void main(String[] args) {
        List<StudentRow> rows = List.of(
                new StudentRow("1XX26CS001", "Rahul Kumar", "CSE", Status.ACTIVE),
                new StudentRow("1XX26CS002", "Ananya Sharma", "CSE", Status.ACTIVE),
                new StudentRow("1XX26EC001", "Vikram Rao", "ECE", Status.ON_LEAVE)
        );

        List<String> activeCseNames = rows.stream()
                .filter(s -> s.status() == Status.ACTIVE && "CSE".equals(s.dept()))
                .map(StudentRow::name)
                .sorted()
                .toList();

        System.out.println("Active CSE Students: " + activeCseNames);
    }
}
