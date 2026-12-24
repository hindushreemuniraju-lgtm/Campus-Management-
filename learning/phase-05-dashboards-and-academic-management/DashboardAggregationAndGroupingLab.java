import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Phase 5 Java Learning Lab:
 * Demonstrates Java Streams groupingBy, counting, distinct filtering, and
 * immutable DTO records used to power SmartCampus role-based dashboards.
 */
public class DashboardAggregationAndGroupingLab {

    public record StudentSummary(String usn, String departmentCode, int semester, boolean activeAccount) {}

    public record TeacherAssignment(String facultyId, String subjectCode, String sectionName) {}

    public static void main(String[] args) {
        List<StudentSummary> students = List.of(
                new StudentSummary("1XX26CS001", "CSE", 3, true),
                new StudentSummary("1XX26CS002", "CSE", 3, false),
                new StudentSummary("1XX26EC001", "ECE", 1, true),
                new StudentSummary("1XX26CS003", "CSE", 5, true)
        );

        Map<String, Long> byDepartment = students.stream()
                .collect(Collectors.groupingBy(StudentSummary::departmentCode, Collectors.counting()));

        long activeAccounts = students.stream()
                .filter(StudentSummary::activeAccount)
                .count();

        List<TeacherAssignment> assignments = List.of(
                new TeacherAssignment("FAC101", "CS301", "A"),
                new TeacherAssignment("FAC101", "CS301", "B"),
                new TeacherAssignment("FAC101", "CS302", "A")
        );

        long distinctSubjects = assignments.stream()
                .map(TeacherAssignment::subjectCode)
                .distinct()
                .count();

        System.out.println("Students by Department: " + byDepartment);
        System.out.println("Active Accounts: " + activeAccounts + " / " + students.size());
        System.out.println("FAC101 Distinct Subjects: " + distinctSubjects);
    }
}
