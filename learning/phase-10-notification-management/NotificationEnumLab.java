/**
 * Phase 10 Java Learning Lab 1:
 * Rich Java enums with fields & methods for notification event categories and security flags.
 */
public class NotificationEnumLab {
    enum EventType {
        ACCOUNT_INVITATION("SECURITY", true),
        ATTENDANCE_ABSENT("ATTENDANCE", false),
        INTERNAL_MARKS_PUBLISHED("MARKS", false);

        private final String category;
        private final boolean mandatory;

        EventType(String category, boolean mandatory) {
            this.category = category;
            this.mandatory = mandatory;
        }

        public String category() { return category; }
        public boolean isMandatory() { return mandatory; }
    }

    public static void main(String[] args) {
        for (EventType t : EventType.values()) {
            System.out.println(t.name() + " -> category=" + t.category() + ", mandatory=" + t.isMandatory());
        }
    }
}
