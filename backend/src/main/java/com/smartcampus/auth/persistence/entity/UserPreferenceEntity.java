package com.smartcampus.auth.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_preferences")
public class UserPreferenceEntity {

    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "palette", nullable = false, length = 40)
    private String palette;

    @Column(name = "theme_mode", nullable = false, length = 20)
    private String themeMode;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserPreferenceEntity() {
    }

    public UserPreferenceEntity(UUID userId, String palette, String themeMode, Instant updatedAt) {
        this.userId = userId;
        this.palette = palette;
        this.themeMode = themeMode;
        this.updatedAt = updatedAt;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getPalette() {
        return palette;
    }

    public String getThemeMode() {
        return themeMode;
    }

    public void update(String palette, String themeMode, Instant updatedAt) {
        this.palette = palette;
        this.themeMode = themeMode;
        this.updatedAt = updatedAt;
    }
}
