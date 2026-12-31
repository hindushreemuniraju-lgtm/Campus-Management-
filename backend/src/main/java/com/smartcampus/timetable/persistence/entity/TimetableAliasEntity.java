package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.timetable.domain.TimetableAliasType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "timetable_aliases")
public class TimetableAliasEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "alias_type", nullable = false, length = 20)
    private TimetableAliasType aliasType;

    @Column(name = "alias_text", nullable = false, length = 120)
    private String aliasText;

    @Column(name = "normalized_alias", nullable = false, length = 120)
    private String normalizedAlias;

    @Column(name = "target_id", nullable = false)
    private UUID targetId;

    @Column(name = "target_label", nullable = false, length = 160)
    private String targetLabel;

    @Column(name = "department_id")
    private UUID departmentId;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TimetableAliasEntity() {
    }

    public TimetableAliasEntity(
            UUID id,
            TimetableAliasType aliasType,
            String aliasText,
            String normalizedAlias,
            UUID targetId,
            String targetLabel,
            UUID departmentId,
            String createdBy,
            Instant now
    ) {
        this.id = id;
        this.aliasType = aliasType;
        this.aliasText = aliasText;
        this.normalizedAlias = normalizedAlias;
        this.targetId = targetId;
        this.targetLabel = targetLabel;
        this.departmentId = departmentId;
        this.active = true;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public TimetableAliasType getAliasType() { return aliasType; }
    public String getAliasText() { return aliasText; }
    public String getNormalizedAlias() { return normalizedAlias; }
    public UUID getTargetId() { return targetId; }
    public String getTargetLabel() { return targetLabel; }
    public void setTargetLabel(String targetLabel) { this.targetLabel = targetLabel; }
    public UUID getDepartmentId() { return departmentId; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
