/**
 * Learning Objective: Conditionals, switch expressions, for, enhanced-for, while, do-while.
 * Run: java learning/phase-02-core-java/ControlFlowAndLoopsDemo.java
 * Expected Output:
 *   Role: Student Portal | Semesters: 1 2 3 4 | Total Credits: 14
 * SmartCampus Connection: Role routing and semester/credit iteration.
 * Practice Exercise: Add a while loop that stops when credits exceed 10.
 */
public class ControlFlowAndLoopsDemo {
    public static void main(String[] args) {
        String role = "STUDENT";
        String portal = switch (role) {
            case "STUDENT" -> "Student Portal";
            case "TEACHER" -> "Teacher Portal";
            case "ADMIN" -> "Admin Portal";
            default -> "Unknown Portal";
        };

        int[] credits = {4, 4, 3, 3};
        int totalCredits = 0;
        for (int c : credits) {
            totalCredits += c;
        }

        System.out.print("Role: " + portal + " | Semesters:");
        int sem = 1;
        do {
            System.out.print(" " + sem);
            sem++;
        } while (sem <= 4);

        System.out.println(" | Total Credits: " + totalCredits);
    }
}
