/**
 * Phase 9 Java Learning Lab 7:
 * Assessment lifecycle state transitions (DRAFT -> PUBLISHED -> ARCHIVED).
 */
public class AssessmentStateTransitionLab {
    enum State { DRAFT, PUBLISHED, ARCHIVED }

    static State publish(State current) {
        if (current != State.DRAFT) {
            throw new IllegalStateException("Only DRAFT assessments can be published (was " + current + ")");
        }
        return State.PUBLISHED;
    }

    public static void main(String[] args) {
        State s = publish(State.DRAFT);
        System.out.println("Transitioned to: " + s);
        try {
            publish(s);
        } catch (IllegalStateException ex) {
            System.out.println("Prevented duplicate publication: " + ex.getMessage());
        }
    }
}
