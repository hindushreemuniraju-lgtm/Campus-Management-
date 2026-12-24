package com.smartcampus.notification.provider;

import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;

/**
 * Strategy interface for notification delivery channels (IN_APP, EMAIL, WHATSAPP, PUSH).
 */
public interface NotificationDeliveryProvider {

    NotificationChannel channel();

    String providerName();

    boolean isLiveEnabled();

    DeliveryResult deliver(NotificationOutboxEntity outbox);

    record DeliveryResult(
            DeliveryStatus status,
            String providerMessageId,
            String errorMessage,
            boolean retryable
    ) {
        public static DeliveryResult delivered(String messageId) {
            return new DeliveryResult(DeliveryStatus.DELIVERED, messageId, null, false);
        }

        public static DeliveryResult accepted(String messageId) {
            return new DeliveryResult(DeliveryStatus.ACCEPTED, messageId, null, false);
        }

        public static DeliveryResult skipped(String reason) {
            return new DeliveryResult(DeliveryStatus.SKIPPED, null, reason, false);
        }

        public static DeliveryResult transientFailure(String error) {
            return new DeliveryResult(DeliveryStatus.RETRY_SCHEDULED, null, error, true);
        }

        public static DeliveryResult permanentFailure(String error) {
            return new DeliveryResult(DeliveryStatus.FAILED, null, error, false);
        }
    }
}
