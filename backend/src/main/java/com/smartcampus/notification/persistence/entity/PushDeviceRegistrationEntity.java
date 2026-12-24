package com.smartcampus.notification.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "push_device_registrations")
public class PushDeviceRegistrationEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "platform", nullable = false, length = 20)
    private String platform;

    @Column(name = "device_token_hash", nullable = false, unique = true, length = 64)
    private String deviceTokenHash;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "registered_at", nullable = false, updatable = false)
    private Instant registeredAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected PushDeviceRegistrationEntity() {
    }

    public PushDeviceRegistrationEntity(
            UUID id,
            UUID userId,
            String platform,
            String deviceTokenHash,
            Instant registeredAt
    ) {
        this.id = id;
        this.userId = userId;
        this.platform = platform;
        this.deviceTokenHash = deviceTokenHash;
        this.active = true;
        this.registeredAt = registeredAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getPlatform() { return platform; }
    public String getDeviceTokenHash() { return deviceTokenHash; }
    public boolean isActive() { return active; }
    public Instant getRegisteredAt() { return registeredAt; }
    public Instant getRevokedAt() { return revokedAt; }

    public void revoke(Instant now) {
        this.active = false;
        this.revokedAt = now;
    }
}
