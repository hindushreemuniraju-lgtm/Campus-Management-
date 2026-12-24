package com.smartcampus.notification.provider;

import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import com.smartcampus.notification.persistence.repository.PushDeviceRegistrationJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Optional push notification adapter for future Android, iOS, and Web Push (Phases 10+/13).
 */
@Component
public class PushNotificationProvider implements NotificationDeliveryProvider {

    private static final Logger log = LoggerFactory.getLogger(PushNotificationProvider.class);

    private final PushDeviceRegistrationJpaRepository deviceRepository;
    private final boolean liveEnabled;

    public PushNotificationProvider(
            PushDeviceRegistrationJpaRepository deviceRepository,
            @Value("${smartcampus.notifications.push.enabled:false}") boolean liveEnabled
    ) {
        this.deviceRepository = deviceRepository;
        this.liveEnabled = liveEnabled;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.PUSH;
    }

    @Override
    public String providerName() {
        return liveEnabled ? "NativePushProvider" : "MockPushProvider (Live Disabled)";
    }

    @Override
    public boolean isLiveEnabled() {
        return liveEnabled;
    }

    @Override
    public DeliveryResult deliver(NotificationOutboxEntity outbox) {
        if (outbox.getRecipientUserId() == null) {
            return DeliveryResult.skipped("Push requires authenticated recipient user");
        }
        if (deviceRepository.findByUserIdAndActiveTrue(outbox.getRecipientUserId()).isEmpty()) {
            return DeliveryResult.skipped("No active registered push devices");
        }
        if (!liveEnabled) {
            log.info("[MOCK PUSH] Outbox={} Event={} Status=ACCEPTED (live push disabled)", outbox.getId(), outbox.getEventType());
            return DeliveryResult.accepted("mock-push-" + outbox.getId());
        }
        return DeliveryResult.transientFailure("Push transport deferred to Phase 13 mobile packaging");
    }
}
