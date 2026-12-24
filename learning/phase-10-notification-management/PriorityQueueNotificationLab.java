import java.util.Comparator;
import java.util.PriorityQueue;

/**
 * Phase 10 Java Learning Lab 6:
 * PriorityQueue ordering urgent security/attendance notifications ahead of normal announcements.
 */
public class PriorityQueueNotificationLab {
    record OutboxTask(int priorityRank, String title) {}

    public static void main(String[] args) {
        PriorityQueue<OutboxTask> queue = new PriorityQueue<>(Comparator.comparingInt(OutboxTask::priorityRank));
        queue.add(new OutboxTask(3, "Campus Announcement"));
        queue.add(new OutboxTask(1, "Account Invitation"));
        queue.add(new OutboxTask(2, "Attendance Shortage"));
        while (!queue.isEmpty()) {
            System.out.println("Dispatching: " + queue.poll().title());
        }
    }
}
