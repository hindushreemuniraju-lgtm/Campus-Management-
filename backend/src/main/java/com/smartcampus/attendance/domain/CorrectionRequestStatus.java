package com.smartcampus.attendance.domain;

/**
 * Lifecycle states of a student attendance correction request.
 */
public enum CorrectionRequestStatus {
    PENDING,
    APPROVED,
    REJECTED,
    EXPIRED
}
