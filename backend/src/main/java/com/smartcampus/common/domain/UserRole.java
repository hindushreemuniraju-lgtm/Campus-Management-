package com.smartcampus.common.domain;

/**
 * Primary system roles in SmartCampus.
 * Using an enum instead of raw Strings prevents invalid role typos at compile time.
 */
public enum UserRole {
    STUDENT("Student"),
    TEACHER("Lecturer / Faculty"),
    ADMIN("Administrator"),
    PRIMARY_ADMIN("Primary Administrator");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
