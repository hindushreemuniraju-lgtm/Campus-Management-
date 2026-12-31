import java.time.Instant;
import java.util.List;

/** Phase 11 Lab 5: Immutable Java records for thread-safe DTOs. */
public class ImmutabilityAndThreadSafetyLab {
    public record SessionSnapshot(String loginId, List<String> roles, Instant expiresAt) {
        public SessionSnapshot {
            roles = List.copyOf(roles);
        }
    }

    public static void main(String[] args) {
        SessionSnapshot snap = new SessionSnapshot("FAC01", List.of("TEACHER"), Instant.parse("2026-12-24T12:00:00Z"));
        System.out.println("Immutable snapshot=" + snap.loginId() + " roles=" + snap.roles());
    }
}
