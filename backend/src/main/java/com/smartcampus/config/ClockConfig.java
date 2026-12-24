package com.smartcampus.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides a centralized UTC {@link Clock} bean.
 * <p>
 * Injecting {@code Clock} instead of calling {@code Instant.now()} directly
 * allows deterministic unit and integration testing of time-sensitive rules,
 * such as the strict 24-hour attendance correction deadline.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock utcClock() {
        return Clock.systemUTC();
    }
}
