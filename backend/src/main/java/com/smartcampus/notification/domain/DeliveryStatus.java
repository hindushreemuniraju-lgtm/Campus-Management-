package com.smartcampus.notification.domain;

public enum DeliveryStatus {
    PENDING,
    PROCESSING,
    RETRY_SCHEDULED,
    ACCEPTED,
    DELIVERED,
    FAILED,
    SKIPPED,
    CANCELLED,
    UNKNOWN
}
