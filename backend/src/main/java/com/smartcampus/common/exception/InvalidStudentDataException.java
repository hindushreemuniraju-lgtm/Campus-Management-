package com.smartcampus.common.exception;

/**
 * Thrown when student domain invariants (name, DOB, USN, contact) fail validation.
 */
public class InvalidStudentDataException extends RuntimeException {

    public InvalidStudentDataException(String message) {
        super(message);
    }
}
