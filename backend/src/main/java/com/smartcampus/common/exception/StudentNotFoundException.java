package com.smartcampus.common.exception;

/**
 * Thrown when a requested student record cannot be found.
 */
public class StudentNotFoundException extends RuntimeException {

    public StudentNotFoundException(String identifier) {
        super("Student not found for identifier: " + identifier);
    }
}
