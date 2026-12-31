package com.smartcampus.timetable.domain;

/**
 * Instructional delivery format or academic activity type for a scheduled timetable entry.
 */
public enum ClassType {
    LECTURE,
    LAB,
    TUTORIAL,
    COUNSELING,
    DEPARTMENT_ACTIVITY,
    COMMUNITY_PROJECT;

    public boolean isActivity() {
        return this == TUTORIAL
                || this == COUNSELING
                || this == DEPARTMENT_ACTIVITY
                || this == COMMUNITY_PROJECT;
    }
}
