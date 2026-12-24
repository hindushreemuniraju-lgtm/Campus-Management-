export type NotificationChannel = 'IN_APP' | 'EMAIL' | 'WHATSAPP' | 'PUSH';
export type NotificationCategory = 'ATTENDANCE' | 'TIMETABLE' | 'MARKS' | 'ANNOUNCEMENTS' | 'SECURITY';
export type NotificationPriority = 'LOW' | 'NORMAL' | 'HIGH' | 'URGENT';
export type DeliveryStatus =
  | 'PENDING'
  | 'PROCESSING'
  | 'RETRY_SCHEDULED'
  | 'ACCEPTED'
  | 'DELIVERED'
  | 'FAILED'
  | 'SKIPPED'
  | 'CANCELLED'
  | 'UNKNOWN';
export type AnnouncementScope = 'ALL_USERS' | 'ALL_STUDENTS' | 'ALL_TEACHERS' | 'DEPARTMENT' | 'SEMESTER' | 'SECTION';
export type AnnouncementStatus = 'DRAFT' | 'SCHEDULED' | 'PUBLISHED' | 'ARCHIVED';

export interface UserNotificationDto {
  recipientId: string;
  notificationId: string;
  eventType: string;
  category: NotificationCategory;
  title: string;
  message: string;
  priority: NotificationPriority;
  actionUrl: string | null;
  read: boolean;
  readAt: string | null;
  createdAt: string;
}

export interface NotificationPreferenceItemDto {
  channel: NotificationChannel;
  category: NotificationCategory;
  enabled: boolean;
  mandatory: boolean;
}

export interface AnnouncementDto {
  id: string;
  title: string;
  message: string;
  priority: NotificationPriority;
  targetScope: AnnouncementScope;
  departmentId: string | null;
  departmentCode: string | null;
  semesterId: string | null;
  semesterNumber: number | null;
  sectionId: string | null;
  sectionName: string | null;
  announcementStatus: AnnouncementStatus;
  scheduledPublishAt: string | null;
  expiresAt: string | null;
  recipientCount: number;
  createdBy: string;
  publishedBy: string | null;
  publishedAt: string | null;
  createdAt: string;
}

export interface ChannelDeliverySummaryDto {
  channel: NotificationChannel;
  pending: number;
  retryScheduled: number;
  acceptedOrDelivered: number;
  failed: number;
  skipped: number;
}

export interface AdminNotificationOverviewDto {
  pendingCount: number;
  retryScheduledCount: number;
  deliveredOrAcceptedCount: number;
  failedCount: number;
  skippedCount: number;
  oldestPendingCreatedAt: string | null;
  byChannel: ChannelDeliverySummaryDto[];
}

export interface OutboxDeliveryViewDto {
  id: string;
  eventType: string;
  channel: NotificationChannel;
  recipientType: string;
  maskedContact: string;
  subject: string | null;
  deliveryStatus: DeliveryStatus;
  attemptCount: number;
  maxAttempts: number;
  nextAttemptAt: string;
  lastError: string | null;
  providerMessageId: string | null;
  createdAt: string;
  completedAt: string | null;
}
