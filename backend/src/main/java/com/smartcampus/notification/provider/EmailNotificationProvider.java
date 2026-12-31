package com.smartcampus.notification.provider;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * SMTP email delivery adapter powered by Spring Mail ({@link JavaMailSender}).
 * Disabled by default in development and tests (acts as a safe mock provider).
 * Never logs SMTP passwords, raw activation tokens, or reset links.
 */
@Component
public class EmailNotificationProvider implements NotificationDeliveryProvider {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationProvider.class);

    private final boolean liveEnabled;
    private final String smtpHost;
    private final int smtpPort;
    private final String smtpUsername;
    private final String smtpPassword;
    private final String fromAddress;
    private final boolean startTls;
    private final boolean sslEnabled;
    private final ObjectMapper objectMapper;
    private JavaMailSender mailSenderOverride;

    public EmailNotificationProvider(boolean liveEnabled, String smtpHost) {
        this(liveEnabled, smtpHost, 587, "", "", "", true, false, new ObjectMapper());
    }

    @Autowired
    public EmailNotificationProvider(
            @Value("${smartcampus.notifications.email.enabled:false}") boolean liveEnabled,
            @Value("${smartcampus.notifications.email.host:}") String smtpHost,
            @Value("${smartcampus.notifications.email.port:587}") int smtpPort,
            @Value("${smartcampus.notifications.email.username:}") String smtpUsername,
            @Value("${smartcampus.notifications.email.password:}") String smtpPassword,
            @Value("${smartcampus.notifications.email.from-address:}") String fromAddress,
            @Value("${smartcampus.notifications.email.starttls:true}") boolean startTls,
            @Value("${smartcampus.notifications.email.ssl:false}") boolean sslEnabled,
            ObjectMapper objectMapper
    ) {
        this.liveEnabled = liveEnabled;
        this.smtpHost = smtpHost != null ? smtpHost.trim() : "";
        this.smtpPort = smtpPort > 0 ? smtpPort : 587;
        this.smtpUsername = smtpUsername != null ? smtpUsername.trim() : "";
        this.smtpPassword = smtpPassword != null ? smtpPassword : "";
        this.fromAddress = fromAddress != null ? fromAddress.trim() : "";
        this.startTls = startTls;
        this.sslEnabled = sslEnabled;
        this.objectMapper = objectMapper;
    }

    void setMailSenderForTest(JavaMailSender mailSender) {
        this.mailSenderOverride = mailSender;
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
        if (smtpHost.isBlank()) {
            return DeliveryResult.permanentFailure("SMTP host is not configured");
        }
        if (fromAddress.isBlank()) {
            return DeliveryResult.permanentFailure("SMTP sender from-address is not configured");
        }

        try {
            JavaMailSender sender = mailSenderOverride != null ? mailSenderOverride : buildJavaMailSender();
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress);
            helper.setTo(outbox.getRecipientContact().trim());
            helper.setSubject(outbox.getSubject() != null ? outbox.getSubject() : "SmartCampus Notification");
            helper.setText(extractHtmlBody(outbox), true);

            sender.send(message);
            String msgId = message.getMessageID() != null && !message.getMessageID().isBlank()
                    ? message.getMessageID()
                    : "smtp-" + UUID.randomUUID();
            log.info("[SMTP EMAIL] Outbox={} Event={} Status=DELIVERED", outbox.getId(), outbox.getEventType());
            return DeliveryResult.delivered(msgId);
        } catch (MailException ex) {
            log.warn("[SMTP EMAIL] Outbox={} Event={} Status=TRANSIENT_FAILURE ErrorType={}",
                    outbox.getId(), outbox.getEventType(), ex.getClass().getSimpleName());
            return DeliveryResult.transientFailure("SMTP delivery failed (" + ex.getClass().getSimpleName() + ")");
        } catch (Exception ex) {
            log.warn("[SMTP EMAIL] Outbox={} Event={} Status=PERMANENT_FAILURE ErrorType={}",
                    outbox.getId(), outbox.getEventType(), ex.getClass().getSimpleName());
            return DeliveryResult.permanentFailure("Email message error (" + ex.getClass().getSimpleName() + ")");
        }
    }

    private JavaMailSender buildJavaMailSender() {
        JavaMailSenderImpl impl = new JavaMailSenderImpl();
        impl.setHost(smtpHost);
        impl.setPort(smtpPort);
        impl.setDefaultEncoding(StandardCharsets.UTF_8.name());
        if (!smtpUsername.isBlank()) {
            impl.setUsername(smtpUsername);
            impl.setPassword(smtpPassword);
        }
        Properties props = impl.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", String.valueOf(!smtpUsername.isBlank()));
        props.put("mail.smtp.starttls.enable", String.valueOf(startTls));
        props.put("mail.smtp.starttls.required", String.valueOf(startTls && !sslEnabled));
        props.put("mail.smtp.ssl.enable", String.valueOf(sslEnabled));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        return impl;
    }

    private String extractHtmlBody(NotificationOutboxEntity outbox) {
        String payload = outbox.getPayloadJson();
        if (payload != null && !payload.isBlank()) {
            try {
                Map<String, Object> map = objectMapper.readValue(payload, new TypeReference<>() {});
                Object html = map.get("htmlBody");
                if (html != null && !String.valueOf(html).isBlank()) {
                    return String.valueOf(html);
                }
            } catch (Exception ignored) {
                // Fall back to safe plain HTML summary
            }
        }
        String safeSubject = (outbox.getSubject() != null ? outbox.getSubject() : "SmartCampus Notification")
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<div style=\"font-family:Inter,Segoe UI,Arial,sans-serif;max-width:600px;margin:0 auto;padding:24px\">"
                + "<h2 style=\"color:#0f766e\">SmartCampus</h2>"
                + "<p>" + safeSubject + "</p>"
                + "</div>";
    }
}
