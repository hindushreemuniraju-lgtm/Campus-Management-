import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Phase 10 Java Learning Lab 5:
 * Grouping notifications by category using Java Streams & Collectors.
 */
public class NotificationCollectionsLab {
    record NotificationItem(String category, String title, boolean read) {}

    public static void main(String[] args) {
        List<NotificationItem> inbox = List.of(
                new NotificationItem("ATTENDANCE", "Absence Alert", false),
                new NotificationItem("MARKS", "IA1 Published", true),
                new NotificationItem("ATTENDANCE", "Shortage Warning", false)
        );
        Map<String, Long> unreadByCat = inbox.stream()
                .filter(n -> !n.read())
                .collect(Collectors.groupingBy(NotificationItem::category, Collectors.counting()));
        System.out.println("Unread by category: " + unreadByCat);
    }
}
