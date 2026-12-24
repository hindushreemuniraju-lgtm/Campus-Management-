package com.smartcampus.timetable.domain;

public enum ImportJobStatus {
    UPLOADED,
    PROCESSING,
    REVIEW_REQUIRED,
    READY_TO_PUBLISH,
    FAILED,
    PUBLISHED,
    CANCELLED,
    EXPIRED
}
