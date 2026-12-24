package com.smartcampus.examination.domain;

public enum AbsentHandlingPolicy {
    TREAT_AS_ZERO_IN_AGGREGATE,
    EXCLUDE_FROM_AVERAGE,
    REQUIRE_ALL_COMPONENTS
}
