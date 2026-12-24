package com.smartcampus.notification.domain;

public enum NotificationEventType {
    ACCOUNT_INVITATION(NotificationCategory.SECURITY, true),
    PASSWORD_RESET(NotificationCategory.SECURITY, true),
    ACCOUNT_STATUS_CHANGED(NotificationCategory.SECURITY, true),
    ATTENDANCE_ABSENT(NotificationCategory.ATTENDANCE, false),
    ATTENDANCE_SHORTAGE(NotificationCategory.ATTENDANCE, false),
    ATTENDANCE_CORRECTION_REQUESTED(NotificationCategory.ATTENDANCE, false),
    ATTENDANCE_CORRECTION_APPROVED(NotificationCategory.ATTENDANCE, false),
    ATTENDANCE_CORRECTION_REJECTED(NotificationCategory.ATTENDANCE, false),
    ATTENDANCE_CORRECTION_EXPIRING(NotificationCategory.ATTENDANCE, false),
    ATTENDANCE_CORRECTION_EXPIRED(NotificationCategory.ATTENDANCE, false),
    TIMETABLE_PUBLISHED(NotificationCategory.TIMETABLE, false),
    TIMETABLE_UPDATED(NotificationCategory.TIMETABLE, false),
    INTERNAL_MARKS_PUBLISHED(NotificationCategory.MARKS, false),
    CAMPUS_ANNOUNCEMENT(NotificationCategory.ANNOUNCEMENTS, false);

    private final NotificationCategory category;
    private final boolean mandatorySecurity;

    NotificationEventType(NotificationCategory category, boolean mandatorySecurity) {
        this.category = category;
        this.mandatorySecurity = mandatorySecurity;
    }

    public NotificationCategory category() {
        return category;
    }

    public boolean isMandatorySecurity() {
        return mandatorySecurity;
    }
}
