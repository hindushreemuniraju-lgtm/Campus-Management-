import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Phase 6 Java Learning Lab 1:
 * Demonstrates LocalDate, LocalTime, Instant, ZoneId (Asia/Kolkata), and injectable Clock.
 */
public class TimetableDateTimeLab {
    public static void main(String[] args) {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-08-03T04:00:00Z"), ZoneId.of("UTC"));
        ZonedDateTime campusNow = ZonedDateTime.now(fixedClock).withZoneSameInstant(ZoneId.of("Asia/Kolkata"));
        LocalDate today = campusNow.toLocalDate();
        LocalTime nowTime = campusNow.toLocalTime();
        LocalTime classStart = LocalTime.of(9, 0);
        LocalTime classEnd = LocalTime.of(10, 0);
        boolean isLiveNow = !nowTime.isBefore(classStart) && nowTime.isBefore(classEnd);

        System.out.println("Campus Date (IST): " + today + " | Time: " + nowTime + " | Class 09:00-10:00 live? " + isLiveNow);
    }
}
