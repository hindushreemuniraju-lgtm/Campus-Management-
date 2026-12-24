package com.smartcampus.notification.dto;

import com.smartcampus.notification.domain.AnnouncementScope;
import com.smartcampus.notification.domain.AnnouncementStatus;
import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationCategory;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.domain.NotificationPriority;
import com.smartcampus.notification.domain.RecipientType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record UserNotificationDto(
            UUID recipientId,
            UUID notificationId,
            NotificationEventType eventType,
            NotificationCategory category,
            String title,
            String message,
            NotificationPriority priority,
            String actionUrl,
            boolean read,
            Instant readAt,
            Instant createdAt
    ) {}

    public record UnreadCountDto(long unreadCount) {}

    public record NotificationPreferenceItemDto(
            NotificationChannel channel,
            NotificationCategory category,
            boolean enabled,
            boolean mandatory
    ) {}

    public record UpdatePreferenceItemRequest(
            @NotNull NotificationChannel channel,
            @NotNull NotificationCategory category,
            boolean enabled
    ) {}

    public record UpdatePreferencesRequest(
            @NotEmpty List<UpdatePreferenceItemRequest> preferences
    ) {}

    public record CreateAnnouncementRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 4000) String message,
            @NotNull NotificationPriority priority,
            @NotNull AnnouncementScope targetScope,
            UUID departmentId,
            UUID semesterId,
            UUID sectionId,
            Instant scheduledPublishAt,
            Instant expiresAt
    ) {}

    public record UpdateAnnouncementRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 4000) String message,
            @NotNull NotificationPriority priority,
            Instant scheduledPublishAt,
            Instant expiresAt
    ) {}

    public record AnnouncementDto(
            UUID id,
            String title,
            String message,
            NotificationPriority priority,
            AnnouncementScope targetScope,
            UUID departmentId,
            String departmentCode,
            UUID semesterId,
            Integer semesterNumber,
            UUID sectionId,
            String sectionName,
            AnnouncementStatus announcementStatus,
            Instant scheduledPublishAt,
            Instant expiresAt,
            int recipientCount,
            String createdBy,
            String publishedBy,
            Instant publishedAt,
            Instant createdAt
    ) {}

    public record ChannelDeliverySummaryDto(
            NotificationChannel channel,
            long pending,
            long retryScheduled,
            long acceptedOrDelivered,
            long failed,
            long skipped
    ) {}

    public record AdminNotificationOverviewDto(
            long pendingCount,
            long retryScheduledCount,
            long deliveredOrAcceptedCount,
            long failedCount,
            long skippedCount,
            Instant oldestPendingCreatedAt,
            List<ChannelDeliverySummaryDto> byChannel
    ) {}

    public record OutboxDeliveryViewDto(
            UUID id,
            NotificationEventType eventType,
            NotificationChannel channel,
            RecipientType recipientType,
            String maskedContact,
            String subject,
            DeliveryStatus deliveryStatus,
            int attemptCount,
            int maxAttempts,
            Instant nextAttemptAt,
            String lastError,
            String providerMessageId,
            Instant createdAt,
            Instant completedAt
    ) {}

    public record DeliveryAttemptViewDto(
            UUID id,
            UUID outboxId,
            int attemptNumber,
            String providerName,
            DeliveryStatus outcomeStatus,
            String providerMessageId,
            String errorSummary,
            Instant attemptedAt,
            long durationMs
    ) {}

    public record RegisterPushDeviceRequest(
            @NotBlank String platform,
            @NotBlank String deviceToken
    ) {}
}
