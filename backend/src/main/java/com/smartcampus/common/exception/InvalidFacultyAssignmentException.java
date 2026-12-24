package com.smartcampus.common.exception;

/**
 * Thrown when a faculty teaching assignment is invalid or conflicting.
 */
public class InvalidFacultyAssignmentException extends RuntimeException {

    public InvalidFacultyAssignmentException(String message) {
        super(message);
    }
}
