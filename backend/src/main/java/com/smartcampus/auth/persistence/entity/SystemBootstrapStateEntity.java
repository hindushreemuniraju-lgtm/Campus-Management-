package com.smartcampus.auth.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Records irreversible one-time system bootstrap milestones (for example,
 * {@code PRIMARY_ADMIN_INITIALIZED}) so bootstrap environment variables cannot
 * be reused after initial administrator provisioning.
 */
@Entity
@Table(name = "system_bootstrap_state")
public class SystemBootstrapStateEntity {

    @Id
    @Column(name = "bootstrap_key", nullable = false, length = 64)
    private String bootstrapKey;

    @Column(name = "initialized_at", nullable = false)
    private Instant initializedAt;

    @Column(name = "initialized_by", nullable = false, length = 64)
    private String initializedBy;

    protected SystemBootstrapStateEntity() {
    }

    public SystemBootstrapStateEntity(String bootstrapKey, Instant initializedAt, String initializedBy) {
        this.bootstrapKey = bootstrapKey;
        this.initializedAt = initializedAt;
        this.initializedBy = initializedBy;
    }

    public String getBootstrapKey() {
        return bootstrapKey;
    }

    public Instant getInitializedAt() {
        return initializedAt;
    }

    public String getInitializedBy() {
        return initializedBy;
    }
}
