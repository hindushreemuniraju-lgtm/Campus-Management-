package com.smartcampus;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration test verifying Spring context startup, PostgreSQL connectivity,
 * and Flyway baseline migration using Testcontainers.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class SmartCampusApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private Clock clock;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoadsAndFlywayMigrationApplied() {
        assertThat(clock).isNotNull();
        String phase = jdbcTemplate.queryForObject(
                "SELECT meta_value FROM system_metadata WHERE meta_key = 'schema.phase'",
                String.class
        );
        assertThat(phase).isEqualTo("phase-1-foundation");
    }
}
