/**
 * Learning Objective: 1D/2D arrays, Strings, StringBuilder, method overloading, and varargs.
 * Run: java learning/phase-02-core-java/ArraysAndStringsDemo.java
 * Expected Output:
 *   Temp Credential Preview: RAH15082007
 *   Period 1 Subject: CS301
 *   Average Score: 25.00
 * SmartCampus Connection: Name formatting, timetable grid, and marks averaging.
 * Practice Exercise: Handle names shorter than 3 characters safely.
 */
public class ArraysAndStringsDemo {
    public static void main(String[] args) {
        String firstName = "Rahul";
        String dobDigits = "15082007";
        StringBuilder code = new StringBuilder();
        code.append(firstName.substring(0, 3).toUpperCase()).append(dobDigits);
        System.out.println("Temp Credential Preview: " + code);

        String[][] timetableGrid = {
                {"CS301", "CS302"},
                {"CS303", "CS301L"}
        };
        System.out.println("Period 1 Subject: " + timetableGrid[0][0]);
        System.out.printf("Average Score: %.2f%n", average(24, 26, 25));
    }

    static double average(int... scores) {
        int sum = 0;
        for (int s : scores) {
            sum += s;
        }
        return scores.length == 0 ? 0.0 : (double) sum / scores.length;
    }
}
