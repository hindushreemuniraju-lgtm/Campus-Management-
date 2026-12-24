package com.smartcampus.notification.provider;

import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Optional SMTP email delivery adapter.
 * Disabled by default; acts as a safe local mock provider in development and automated tests.
 */
@Component
public class EmailNotificationProvider implements NotificationDeliveryProvider {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationProvider.class);

    private final boolean liveEnabled;
    private final String smtpHost;

    public EmailNotificationProvider(
            @Value("${smartcampus.notifications.email.enabled:false}") boolean liveEnabled,
            @Value("${smartcampus.notifications.email.host:}") String smtpHost
    ) {
        this.liveEnabled = liveEnabled;
        this.smtpHost = smtpHost;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public String providerName() {
        return liveEnabled ? "SmtpEmailProvider" : "MockEmailProvider (Live Disabled)";
    }

    @Override
    public boolean isLiveEnabled() {
        return liveEnabled;
    }

    @Override
    public DeliveryResult deliver(NotificationOutboxEntity outbox) {
        if (outbox.getRecipientContact() == null || outbox.getRecipientContact().isBlank()) {
            return DeliveryResult.permanentFailure("Recipient email address is missing");
        }
        if (!liveEnabled) {
            log.info("[MOCK EMAIL] Outbox={} Event={} Status=ACCEPTED (live SMTP disabled; no real email sent)",
                    outbox.getId(), outbox.getEventType());
            return DeliveryResult.accepted("mock-email-" + outbox.getId());
        }
        if (smtpHost == null || smtpHost.isBlank()) {
            return DeliveryResult.permanentFailure("SMTP host is not configured");
        }
        // Live SMTP integration point (kept non-blocking & credential-free until institutional SMTP is configured)
        return DeliveryResult.transientFailure("Live SMTP transport not configured in this environment");
    }
}
