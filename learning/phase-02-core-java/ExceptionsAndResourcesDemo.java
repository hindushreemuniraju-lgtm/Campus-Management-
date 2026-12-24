import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;

/**
 * Learning Objective: Custom exceptions, try-catch-finally, and try-with-resources.
 * Run: java learning/phase-02-core-java/ExceptionsAndResourcesDemo.java
 * Expected Output:
 *   Read header: usn,student_name
 *   Caught domain exception: Attendance is locked after 24 hours
 * SmartCampus Connection: Safe CSV stream closing and 24-hour lock exceptions.
 * Practice Exercise: Throw a custom exception if a CSV row has fewer than 2 columns.
 */
public class ExceptionsAndResourcesDemo {
    static class AttendanceLockedException extends RuntimeException {
        AttendanceLockedException(String msg) { super(msg); }
    }

    public static void main(String[] args) {
        String csv = "usn,student_name\n1XX26CS001,Rahul Kumar";
        try (BufferedReader reader = new BufferedReader(new StringReader(csv))) {
            System.out.println("Read header: " + reader.readLine());
        } catch (IOException ex) {
            System.err.println("I/O error: " + ex.getMessage());
        }

        try {
            throw new AttendanceLockedException("Attendance is locked after 24 hours");
        } catch (AttendanceLockedException ex) {
            System.out.println("Caught domain exception: " + ex.getMessage());
        }
    }
}
