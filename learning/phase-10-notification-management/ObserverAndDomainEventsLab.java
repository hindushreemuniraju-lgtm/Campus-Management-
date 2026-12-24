import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Phase 10 Java Learning Lab 4:
 * Observer / domain event pattern decoupling academic actions from notification listeners.
 */
public class ObserverAndDomainEventsLab {
    record MarksPublishedEvent(String subjectCode, int studentCount) {}

    public static void main(String[] args) {
        List<Consumer<MarksPublishedEvent>> listeners = new ArrayList<>();
        listeners.add(e -> System.out.println("Outbox listener queued IN_APP for " + e.subjectCode() + " (" + e.studentCount() + " students)"));
        MarksPublishedEvent event = new MarksPublishedEvent("CS301", 60);
        listeners.forEach(l -> l.accept(event));
    }
}
