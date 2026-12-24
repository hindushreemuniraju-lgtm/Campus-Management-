/**
 * Learning Objective: Variables, primitive vs reference types, constants, and operators.
 * Run: java learning/phase-02-core-java/VariablesAndOperatorsDemo.java
 * Expected Output:
 *   Student: Rahul Kumar | Attended: 42/48 | Pct: 87.50% | Eligible: true
 * SmartCampus Connection: VTU 85% attendance eligibility checks and constant thresholds.
 * Practice Exercise: Change minThreshold to 90.0 and observe eligibility output.
 */
public class VariablesAndOperatorsDemo {
    private static final double MIN_ATTENDANCE_THRESHOLD = 85.0;

    public static void main(String[] args) {
        String studentName = "Rahul Kumar"; // Reference type
        int presentClasses = 42;            // Primitive int
        int conductedClasses = 48;
        double percentage = (double) presentClasses / conductedClasses * 100.0; // Type casting
        boolean eligible = percentage >= MIN_ATTENDANCE_THRESHOLD && conductedClasses > 0;

        System.out.printf("Student: %s | Attended: %d/%d | Pct: %.2f%% | Eligible: %s%n",
                studentName, presentClasses, conductedClasses, percentage, eligible);
    }
}
