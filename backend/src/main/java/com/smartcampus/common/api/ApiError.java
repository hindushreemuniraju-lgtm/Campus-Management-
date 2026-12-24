package com.smartcampus.common.api;

import java.time.Instant;
import java.util.List;

/**
 * Standardized error payload returned by {@code GlobalExceptionHandler}.
 *
 * @param success   always {@code false} for error responses
 * @param code      machine-readable error code
 * @param message   safe, user-facing error summary
 * @param details   optional field-level validation messages
 * @param timestamp UTC timestamp of the error
 */
public record ApiError(
        boolean success,
        String code,
        String message,
        List<String> details,
        Instant timestamp
) {
    public static ApiError of(String code, String message, List<String> details, Instant timestamp) {
        return new ApiError(false, code, message, details == null ? List.of() : details, timestamp);
    }
}
