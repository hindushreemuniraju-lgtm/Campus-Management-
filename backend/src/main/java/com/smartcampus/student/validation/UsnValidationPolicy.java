package com.smartcampus.student.validation;

import com.smartcampus.common.domain.StudentUsn;

/**
 * Strategy interface for validating institutional USN formats.
 * Keeps institution-specific USN patterns configurable rather than hardcoded.
 */
public interface UsnValidationPolicy {

    boolean isValid(StudentUsn usn);

    String policyDescription();
}
