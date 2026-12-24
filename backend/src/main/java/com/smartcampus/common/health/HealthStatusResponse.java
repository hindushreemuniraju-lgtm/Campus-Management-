package com.smartcampus.common.health;

import java.time.Instant;

/**
 * Public-safe health status payload.
 * Intentionally omits internal hostnames, credentials, and driver details.
 */
public record HealthStatusResponse(
        String status,
        String application,
        String phase,
        String database,
        Instant timestamp
) {
}
