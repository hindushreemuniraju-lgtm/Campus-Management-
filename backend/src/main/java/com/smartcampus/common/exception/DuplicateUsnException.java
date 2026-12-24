package com.smartcampus.common.exception;

/**
 * Thrown when attempting to register a student with a USN that already exists.
 */
public class DuplicateUsnException extends RuntimeException {

    public DuplicateUsnException(String usn) {
        super("Student with USN already exists: " + usn);
    }
}
