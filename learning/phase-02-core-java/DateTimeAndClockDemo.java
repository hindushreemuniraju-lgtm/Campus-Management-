import java.time.*;
import java.time.format.DateTimeFormatter;

/**
 * Learning Objective: Instant, Clock, ZoneId (Asia/Kolkata), Duration, and 24-hour lock math.
 * Run: java learning/phase-02-core-java/DateTimeAndClockDemo.java
 * Expected Output:
 *   Submitted (UTC): 2026-12-22T05:00:00Z
 *   Deadline (IST):  23-12-2026, 10:30 AM
 *   Before deadline allowed? true
 *   At exact deadline allowed? false
 * SmartCampus Connection: Strict 24-hour attendance correction deadline enforcement.
 * Practice Exercise: Test 23 hours 59 minutes after submission.
 */
public class DateTimeAndClockDemo {
    public static void main(String[] args) {
        Instant submittedUtc = Instant.parse("2026-12-22T05:00:00Z"); // 10:30 AM IST
        Instant lockUtc = submittedUtc.plus(Duration.ofHours(24));
        ZoneId ist = ZoneId.of("Asia/Kolkata");

        String formattedDeadline = lockUtc.atZone(ist)
                .format(DateTimeFormatter.ofPattern("dd-MM-yyyy, hh:mm a"));

        Clock beforeClock = Clock.fixed(submittedUtc.plus(Duration.ofHours(23)), ZoneOffset.UTC);
        Clock exactDeadlineClock = Clock.fixed(lockUtc, ZoneOffset.UTC);

        System.out.println("Submitted (UTC): " + submittedUtc);
        System.out.println("Deadline (IST):  " + formattedDeadline);
        System.out.println("Before deadline allowed? " + beforeClock.instant().isBefore(lockUtc));
        System.out.println("At exact deadline allowed? " + exactDeadlineClock.instant().isBefore(lockUtc));
    }
}
