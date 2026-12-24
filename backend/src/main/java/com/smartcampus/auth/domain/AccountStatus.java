package com.smartcampus.auth.domain;

/**
 * Lifecycle state of an authentication account.
 */
public enum AccountStatus {
    PENDING_ACTIVATION,
    ACTIVE,
    TEMPORARILY_LOCKED,
    DISABLED
}
