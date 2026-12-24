import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Phase 7 Java Learning Lab 5:
 * Demonstrates HashSet duplicate student detection and completeness validation.
 */
public class AttendanceDuplicateValidationLab {
    public static void main(String[] args) {
        List<String> payloadUsns = List.of("1XX26CS001", "1XX26CS001", "1XX26CS002");
        Set<String> seen = new HashSet<>();
        for (String usn : payloadUsns) {
            if (!seen.add(usn)) {
                System.out.println("Duplicate USN rejected: " + usn);
            }
        }
    }
}
