package com.smartcampus.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartcampus.notification.domain.NotificationCategory;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.provider.EmailNotificationProvider;
import com.smartcampus.notification.provider.NotificationProviderFactory;
import com.smartcampus.notification.provider.WhatsAppNotificationProvider;
import com.smartcampus.notification.service.NotificationCentreService;
import com.smartcampus.notification.service.NotificationOutboxWorker;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class NotificationOutboxUnitTest {

    @Test
    void computesBoundedExponentialBackoffWithJitter() {
        Instant base = Instant.parse("2026-12-23T10:00:00Z");
        Instant retry1 = NotificationOutboxWorker.computeNextRetry(base, 1);
        Instant retry2 = NotificationOutboxWorker.computeNextRetry(base, 2);
        Instant retry10 = NotificationOutboxWorker.computeNextRetry(base, 10);

        assertThat(retry1).isAfterOrEqualTo(base.plusSeconds(15));
        assertThat(retry2).isAfterOrEqualTo(base.plusSeconds(30));
        assertThat(retry10).isBeforeOrEqualTo(base.plusSeconds(4320)); // 3600s cap + 20% jitter
    }

    @Test
    void masksContactsAndRoutesChannelsByStrategyFactory() {
        assertThat(NotificationCentreService.maskContact("rahul.kumar@smartcampus.edu"))
                .isEqualTo("ra***@smartcampus.edu");
        assertThat(NotificationCentreService.maskContact("+919876543210"))
                .isEqualTo("******3210");

        assertThat(NotificationEventType.ACCOUNT_INVITATION.isMandatorySecurity()).isTrue();
        assertThat(NotificationEventType.PASSWORD_RESET.category()).isEqualTo(NotificationCategory.SECURITY);
        assertThat(NotificationEventType.ATTENDANCE_ABSENT.isMandatorySecurity()).isFalse();

        NotificationProviderFactory factory = new NotificationProviderFactory(List.of(
                new EmailNotificationProvider(false, ""),
                new WhatsAppNotificationProvider(false)
        ));
        assertThat(factory.getProvider(NotificationChannel.EMAIL).isLiveEnabled()).isFalse();
        assertThat(factory.getProvider(NotificationChannel.WHATSAPP).providerName()).contains("MockWhatsAppProvider");
    }
}
