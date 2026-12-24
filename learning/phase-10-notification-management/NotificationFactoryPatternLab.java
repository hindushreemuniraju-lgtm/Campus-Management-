import java.util.EnumMap;
import java.util.Map;

/**
 * Phase 10 Java Learning Lab 3:
 * Factory pattern selecting a delivery channel provider by enum key.
 */
public class NotificationFactoryPatternLab {
    enum Channel { IN_APP, EMAIL, WHATSAPP }

    public static void main(String[] args) {
        Map<Channel, String> registry = new EnumMap<>(Channel.class);
        registry.put(Channel.IN_APP, "InAppDatabaseProvider");
        registry.put(Channel.EMAIL, "MockEmailProvider");
        registry.put(Channel.WHATSAPP, "MockWhatsAppProvider");
        System.out.println("Selected for EMAIL: " + registry.get(Channel.EMAIL));
    }
}
