package com.smartcampus.timetable.domain;

/**
 * Lifecycle state of a CSV/Excel timetable upload batch.
 */
public enum UploadBatchStatus {
    PREVIEWED,
    CONFIRMED,
    FAILED
}
