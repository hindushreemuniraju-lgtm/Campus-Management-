package com.smartcampus.notification.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationPriority;
import com.smartcampus.notification.persistence.entity.NotificationEntity;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import com.smartcampus.notification.persistence.entity.NotificationRecipientEntity;
import com.smartcampus.notification.persistence.repository.NotificationJpaRepository;
import com.smartcampus.notification.persistence.repository.NotificationRecipientJpaRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class InAppNotificationProvider implements NotificationDeliveryProvider {

    private final NotificationJpaRepository notificationRepository;
    private final NotificationRecipientJpaRepository recipientRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public InAppNotificationProvider(
            NotificationJpaRepository notificationRepository,
            NotificationRecipientJpaRepository recipientRepository,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.notificationRepository = notificationRepository;
        this.recipientRepository = recipientRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.IN_APP;
    }

    @Override
    public String providerName() {
        return "InAppDatabaseProvider";
    }

    @Override
    public boolean isLiveEnabled() {
        return true;
    }

    @Override
    public DeliveryResult deliver(NotificationOutboxEntity outbox) {
        if (outbox.getRecipientUserId() == null) {
            return DeliveryResult.permanentFailure("IN_APP notification requires recipientUserId");
        }
        try {
            JsonNode payload = objectMapper.readTree(outbox.getPayloadJson());
            String title = payload.path("title").asText(outbox.getSubject() != null ? outbox.getSubject() : outbox.getEventType().name());
            String message = payload.path("message").asText("You have a new SmartCampus notification.");
            String actionUrl = payload.path("actionUrl").asText(null);
            String prioRaw = payload.path("priority").asText("NORMAL");
            NotificationPriority priority = NotificationPriority.valueOf(prioRaw);

            NotificationEntity notification = notificationRepository
                    .findByDeduplicationKey(outbox.getDeduplicationKey())
                    .orElseGet(() -> notificationRepository.save(new NotificationEntity(
                            UUID.randomUUID(),
                            outbox.getEventType(),
                            title,
                            message,
                            priority,
                            actionUrl,
                            outbox.getReferenceType(),
                            outbox.getReferenceId(),
                            outbox.getDeduplicationKey(),
                            clock.instant(),
                            outbox.getExpiresAt()
                    )));

            NotificationRecipientEntity recipient = recipientRepository.save(new NotificationRecipientEntity(
                    UUID.randomUUID(),
                    notification,
                    outbox.getRecipientUserId(),
                    clock.instant()
            ));
            return DeliveryResult.delivered("inapp-" + recipient.getId());
        } catch (Exception ex) {
            return DeliveryResult.permanentFailure("Failed to persist in-app notification: " + ex.getMessage());
        }
    }
}
