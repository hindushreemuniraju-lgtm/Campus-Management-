/**
 * Learning Objective: Classes, constructor overloading, encapsulation, interfaces, and polymorphism.
 * Run: java learning/phase-02-core-java/OopPolymorphismDemo.java
 * Expected Output:
 *   [MOCK WHATSAPP] To Parent of 1XX26CS001: Absent for CS301
 *   [EMAIL] To faculty@example.edu: Attendance summary ready
 * SmartCampus Connection: NotificationProvider interface for Mock vs WhatsApp Cloud API.
 * Practice Exercise: Add a SmsNotificationSender implementation.
 */
public class OopPolymorphismDemo {
    interface NotificationSender {
        void send(String recipient, String message);
    }

    static class MockWhatsAppSender implements NotificationSender {
        @Override
        public void send(String recipient, String message) {
            System.out.println("[MOCK WHATSAPP] To " + recipient + ": " + message);
        }
    }

    static class EmailSender implements NotificationSender {
        @Override
        public void send(String recipient, String message) {
            System.out.println("[EMAIL] To " + recipient + ": " + message);
        }
    }

    public static void main(String[] args) {
        NotificationSender whatsapp = new MockWhatsAppSender();
        NotificationSender email = new EmailSender();
        whatsapp.send("Parent of 1XX26CS001", "Absent for CS301");
        email.send("faculty@example.edu", "Attendance summary ready");
    }
}
