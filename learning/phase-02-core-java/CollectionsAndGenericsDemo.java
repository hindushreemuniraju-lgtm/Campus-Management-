import java.util.*;

/**
 * Learning Objective: List, Set, Map, Queue, PriorityQueue, and Generics.
 * Run: java learning/phase-02-core-java/CollectionsAndGenericsDemo.java
 * Expected Output:
 *   Unique USNs: [1XX26CS001, 1XX26CS002]
 *   Lookup 1XX26CS001: Rahul Kumar
 *   Next Outbox Priority Task: Urgent 24h Alert
 * SmartCampus Connection: Duplicate USN prevention, O(1) lookup, and notification queues.
 * Practice Exercise: Group students by department using Map<String, List<String>>.
 */
public class CollectionsAndGenericsDemo {
    record Box<T>(T value) {}

    public static void main(String[] args) {
        Set<String> usns = new LinkedHashSet<>(List.of("1XX26CS001", "1XX26CS002", "1XX26CS001"));
        System.out.println("Unique USNs: " + usns);

        Map<String, String> byUsn = new HashMap<>();
        byUsn.put("1XX26CS001", "Rahul Kumar");
        byUsn.put("1XX26CS002", "Ananya Sharma");
        System.out.println("Lookup 1XX26CS001: " + byUsn.get("1XX26CS001"));

        Queue<String> queue = new ArrayDeque<>();
        queue.offer("Urgent 24h Alert");
        System.out.println("Next Outbox Priority Task: " + new Box<>(queue.poll()).value());
    }
}
