package com.smartcampus.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.domain.RecipientType;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import com.smartcampus.notification.provider.EmailNotificationProvider;
import com.smartcampus.notification.provider.NotificationDeliveryProvider.DeliveryResult;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.Instant;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

class EmailNotificationProviderTest {

    private NotificationOutboxEntity sampleOutbox(String recipient, String payloadJson) {
        return new NotificationOutboxEntity(
                UUID.randomUUID(),
                NotificationEventType.ACCOUNT_INVITATION,
                NotificationChannel.EMAIL,
                "dedup-" + UUID.randomUUID(),
                UUID.randomUUID(),
                recipient,
                RecipientType.USER,
                "Activate your SmartCampus account",
                payloadJson,
                "USER_ACCOUNT",
                UUID.randomUUID(),
                true,
                5,
                Instant.now(),
                Instant.now().plusSeconds(3600)
        );
    }

    @Test
    void returnsAcceptedInMockModeWithoutSending() {
        EmailNotificationProvider provider = new EmailNotificationProvider(false, "");
        DeliveryResult res = provider.deliver(sampleOutbox("student@college.edu", "{}"));
        assertThat(res.status()).isEqualTo(DeliveryStatus.ACCEPTED);
        assertThat(res.providerMessageId()).startsWith("mock-email-");
    }

    @Test
    void failsPermanentlyWhenLiveEnabledWithoutHostOrFromAddress() {
        EmailNotificationProvider noHost = new EmailNotificationProvider(
                true, "", 587, "user", "secret", "noreply@college.edu", true, false, new ObjectMapper());
        assertThat(noHost.deliver(sampleOutbox("a@b.edu", "{}")).status()).isEqualTo(DeliveryStatus.FAILED);

        EmailNotificationProvider noFrom = new EmailNotificationProvider(
                true, "smtp.example.com", 587, "user", "secret", "", true, false, new ObjectMapper());
        assertThat(noFrom.deliver(sampleOutbox("a@b.edu", "{}")).status()).isEqualTo(DeliveryStatus.FAILED);
    }

    @Test
    void sendsHtmlMimeMessageWhenLiveEnabled() throws Exception {
        EmailNotificationProvider provider = new EmailNotificationProvider(
                true, "smtp.example.com", 587, "user", "super-secret-pw", "noreply@college.edu",
                true, false, new ObjectMapper());
        JavaMailSender sender = mock(JavaMailSender.class);
        MimeMessage mime = new MimeMessage(Session.getInstance(new Properties()));
        when(sender.createMimeMessage()).thenReturn(mime);

        var field = EmailNotificationProvider.class.getDeclaredMethod("setMailSenderForTest", JavaMailSender.class);
        field.setAccessible(true);
        field.invoke(provider, sender);

        String payload = "{\"htmlBody\":\"<p>Hello SmartCampus</p>\"}";
        DeliveryResult res = provider.deliver(sampleOutbox("student@college.edu", payload));

        assertThat(res.status()).isEqualTo(DeliveryStatus.DELIVERED);
        verify(sender).send(mime);
        assertThat(mime.getSubject()).isEqualTo("Activate your SmartCampus account");
        assertThat(mime.getFrom()[0].toString()).isEqualTo("noreply@college.edu");
        assertThat(mime.getAllRecipients()[0].toString()).isEqualTo("student@college.edu");
        assertThat(String.valueOf(mime.getContent())).contains("Hello SmartCampus");
    }

    @Test
    void returnsTransientFailureWithoutLeakingSmtpCredentialsOnMailException() throws Exception {
        EmailNotificationProvider provider = new EmailNotificationProvider(
                true, "smtp.example.com", 587, "user", "super-secret-pw", "noreply@college.edu",
                true, false, new ObjectMapper());
        JavaMailSender sender = mock(JavaMailSender.class);
        when(sender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        doThrow(new MailSendException("auth failed for super-secret-pw")).when(sender).send(any(MimeMessage.class));

        var field = EmailNotificationProvider.class.getDeclaredMethod("setMailSenderForTest", JavaMailSender.class);
        field.setAccessible(true);
        field.invoke(provider, sender);

        DeliveryResult res = provider.deliver(sampleOutbox("student@college.edu", "{}"));
        assertThat(res.retryable()).isTrue();
        assertThat(res.errorMessage()).doesNotContain("super-secret-pw");
    }
}
