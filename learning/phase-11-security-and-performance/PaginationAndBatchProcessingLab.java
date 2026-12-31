import java.util.List;

/** Phase 11 Lab 11: Bounded pagination slicing to prevent unbounded memory loads. */
public class PaginationAndBatchProcessingLab {
    public static void main(String[] args) {
        List<String> students = List.of("1XX26CS001", "1XX26CS002", "1XX26CS003", "1XX26CS004", "1XX26CS005");
        int pageSize = 2;
        for (int i = 0; i < students.size(); i += pageSize) {
            List<String> batch = students.subList(i, Math.min(i + pageSize, students.size()));
            System.out.println("Batch: " + batch);
        }
    }
}
