package com.smartcampus.common.exception;

/**
 * Thrown when department or subject domain data is invalid.
 */
public class InvalidSubjectException extends RuntimeException {

    public InvalidSubjectException(String message) {
        super(message);
    }
}
