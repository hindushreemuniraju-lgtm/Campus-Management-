package com.smartcampus.common.api;

import java.time.Instant;

/**
 * Standard envelope for successful SmartCampus REST API responses.
 *
 * @param success   always {@code true} for successful responses
 * @param data      response payload
 * @param timestamp UTC timestamp when the response was generated
 * @param <T>       payload type
 */
public record ApiResponse<T>(
        boolean success,
        T data,
        Instant timestamp
) {
    public static <T> ApiResponse<T> ok(T data, Instant timestamp) {
        return new ApiResponse<>(true, data, timestamp);
    }
}
