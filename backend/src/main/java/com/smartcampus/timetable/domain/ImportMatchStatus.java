package com.smartcampus.timetable.domain;

public enum ImportMatchStatus {
    EXACT_MATCH,
    SUGGESTED_MATCH,
    UNRECOGNIZED,
    MISSING_REQUIRED,
    CONFLICT,
    BREAK_IGNORED
}
