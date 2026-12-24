/**
 * Phase 10 Java Learning Lab 2:
 * Strategy pattern for interchangeable notification delivery providers (mocked).
 */
public class NotificationStrategyPatternLab {
    interface DeliveryStrategy {
        String send(String recipient, String message);
    }

    public static void main(String[] args) {
        DeliveryStrategy mockEmail = (r, m) -> "[MOCK EMAIL] to=" + r + " msg=" + m;
        DeliveryStrategy mockWa = (r, m) -> "[MOCK WHATSAPP] to=" + r + " msg=" + m;
        System.out.println(mockEmail.send("student@smartcampus.edu", "Activate your account"));
        System.out.println(mockWa.send("******3210", "Attendance Alert: ABSENT"));
    }
}
