import java.time.LocalTime;

/**
 * Phase 6 Java Learning Lab 2:
 * Demonstrates half-open interval overlap [start, end): startA < endB && startB < endA.
 */
public class IntervalOverlapLab {
    static boolean overlaps(LocalTime startA, LocalTime endA, LocalTime startB, LocalTime endB) {
        return startA.isBefore(endB) && startB.isBefore(endA);
    }

    public static void main(String[] args) {
        boolean adjacent = overlaps(LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(10, 0), LocalTime.of(11, 0));
        boolean colliding = overlaps(LocalTime.of(9, 0), LocalTime.of(10, 30), LocalTime.of(10, 0), LocalTime.of(11, 0));
        System.out.println("Adjacent 09:00-10:00 & 10:00-11:00 overlap? " + adjacent);
        System.out.println("Colliding 09:00-10:30 & 10:00-11:00 overlap? " + colliding);
    }
}
