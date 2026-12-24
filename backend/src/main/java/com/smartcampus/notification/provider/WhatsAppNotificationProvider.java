package com.smartcampus.notification.provider;

import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Replaceable WhatsApp Cloud API adapter.
 * Disabled by default; never automates WhatsApp Web or unofficial endpoints.
 */
@Component
public class WhatsAppNotificationProvider implements NotificationDeliveryProvider {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppNotificationProvider.class);

    private final boolean liveEnabled;

    public WhatsAppNotificationProvider(
            @Value("${smartcampus.notifications.whatsapp.enabled:false}") boolean liveEnabled
    ) {
        this.liveEnabled = liveEnabled;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.WHATSAPP;
    }

    @Override
    public String providerName() {
        return liveEnabled ? "WhatsAppCloudApiProvider" : "MockWhatsAppProvider (Live Disabled)";
    }

    @Override
    public boolean isLiveEnabled() {
        return liveEnabled;
    }

    @Override
    public DeliveryResult deliver(NotificationOutboxEntity outbox) {
        if (outbox.getRecipientContact() == null || outbox.getRecipientContact().isBlank()) {
            return DeliveryResult.permanentFailure("Authorized guardian WhatsApp number is missing");
        }
        if (!liveEnabled) {
            log.info("[MOCK WHATSAPP] Outbox={} Event={} Status=ACCEPTED (live WhatsApp disabled; no real message sent)",
                    outbox.getId(), outbox.getEventType());
            return DeliveryResult.accepted("mock-wa-" + outbox.getId());
        }
        return DeliveryResult.transientFailure("WhatsApp Cloud API credentials not configured in this environment");
    }
}
