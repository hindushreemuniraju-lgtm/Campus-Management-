package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.timetable.domain.ClassType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Institutional policy controlling whether a given {@link ClassType} may be scheduled
 * without an assigned faculty member (always subject to explicit admin confirmation).
 */
@Entity
@Table(name = "timetable_activity_policies")
public class TimetableActivityPolicyEntity {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "class_type", nullable = false, length = 30)
    private ClassType classType;

    @Column(name = "allow_without_faculty", nullable = false)
    private boolean allowWithoutFaculty;

    @Column(name = "requires_admin_confirmation", nullable = false)
    private boolean requiresAdminConfirmation = true;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "updated_by", length = 64)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TimetableActivityPolicyEntity() {
    }

    public TimetableActivityPolicyEntity(
            ClassType classType,
            boolean allowWithoutFaculty,
            boolean requiresAdminConfirmation,
            String description,
            String updatedBy,
            Instant updatedAt
    ) {
        this.classType = classType;
        this.allowWithoutFaculty = allowWithoutFaculty;
        this.requiresAdminConfirmation = requiresAdminConfirmation;
        this.description = description;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public ClassType getClassType() { return classType; }
    public boolean isAllowWithoutFaculty() { return allowWithoutFaculty; }
    public boolean isRequiresAdminConfirmation() { return requiresAdminConfirmation; }
    public String getDescription() { return description; }
    public String getUpdatedBy() { return updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void update(boolean allowWithoutFaculty, boolean requiresAdminConfirmation, String updatedBy, Instant now) {
        this.allowWithoutFaculty = allowWithoutFaculty;
        this.requiresAdminConfirmation = requiresAdminConfirmation;
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }
}
