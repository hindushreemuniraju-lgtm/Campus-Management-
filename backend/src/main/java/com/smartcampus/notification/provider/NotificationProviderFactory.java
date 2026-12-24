package com.smartcampus.notification.provider;

import com.smartcampus.notification.domain.NotificationChannel;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Factory selecting the appropriate {@link NotificationDeliveryProvider} by {@link NotificationChannel}.
 */
@Component
public class NotificationProviderFactory {

    private final Map<NotificationChannel, NotificationDeliveryProvider> providers = new EnumMap<>(NotificationChannel.class);

    public NotificationProviderFactory(List<NotificationDeliveryProvider> providerList) {
        for (NotificationDeliveryProvider p : providerList) {
            providers.put(p.channel(), p);
        }
    }

    public NotificationDeliveryProvider getProvider(NotificationChannel channel) {
        NotificationDeliveryProvider provider = providers.get(channel);
        if (provider == null) {
            throw new IllegalArgumentException("No notification provider registered for channel: " + channel);
        }
        return provider;
    }
}
