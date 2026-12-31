package com.smartcampus.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables background @Scheduled tasks in production/dev while allowing tests to
 * disable background polling against ephemeral Testcontainers databases.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "smartcampus.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
