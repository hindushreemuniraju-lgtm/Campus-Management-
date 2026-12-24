package com.smartcampus.common.exception;

/**
 * Thrown when an academic year, semester, section, or student enrollment is invalid.
 */
public class InvalidAcademicEnrollmentException extends RuntimeException {

    public InvalidAcademicEnrollmentException(String message) {
        super(message);
    }
}
