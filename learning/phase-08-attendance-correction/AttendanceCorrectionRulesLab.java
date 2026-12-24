/**
 * Phase 8 Java Learning Lab 1:
 * Demonstrates strict boolean rules for ABSENT -> PRESENT lecturer-only correction.
 */
public class AttendanceCorrectionRulesLab {
    static boolean canCorrect(String role, boolean isOwner, String current, String target, boolean withinWindow, String reason) {
        return "TEACHER".equals(role)
                && isOwner
                && "ABSENT".equals(current)
                && "PRESENT".equals(target)
                && withinWindow
                && reason != null && !reason.isBlank();
    }

    public static void main(String[] args) {
        System.out.println("Owner teacher ABSENT->PRESENT within 24h: " + canCorrect("TEACHER", true, "ABSENT", "PRESENT", true, "Verified"));
        System.out.println("Admin override attempt: " + canCorrect("ADMIN", false, "ABSENT", "PRESENT", true, "Override"));
        System.out.println("PRESENT->ABSENT attempt: " + canCorrect("TEACHER", true, "PRESENT", "ABSENT", true, "Revert"));
    }
}
