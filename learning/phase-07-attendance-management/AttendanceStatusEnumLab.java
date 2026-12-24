/**
 * Phase 7 Java Learning Lab 1:
 * Demonstrates AttendanceStatus enum safety, methods, and switch expressions.
 */
public class AttendanceStatusEnumLab {
    enum AttendanceStatus {
        PRESENT(true), ABSENT(false);
        private final boolean countsAsAttended;
        AttendanceStatus(boolean countsAsAttended) { this.countsAsAttended = countsAsAttended; }
        public boolean countsAsAttended() { return countsAsAttended; }
    }

    public static void main(String[] args) {
        for (AttendanceStatus status : AttendanceStatus.values()) {
            String label = switch (status) {
                case PRESENT -> "Attended class";
                case ABSENT -> "Missed class (eligible for Phase 8 24h correction)";
            };
            System.out.println(status + " -> " + label + " | counted? " + status.countsAsAttended());
        }
    }
}
