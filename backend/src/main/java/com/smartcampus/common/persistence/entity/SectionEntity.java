package com.smartcampus.common.persistence.entity;

import com.smartcampus.department.persistence.entity.DepartmentEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * JPA entity mapped to {@code sections}.
 */
@Entity
@Table(name = "sections")
public class SectionEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private DepartmentEntity department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    private SemesterEntity semester;

    @Column(name = "section_name", nullable = false, length = 10)
    private String sectionName;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected SectionEntity() {
    }

    public SectionEntity(
            UUID id,
            DepartmentEntity department,
            SemesterEntity semester,
            String sectionName,
            boolean active
    ) {
        this.id = id;
        this.department = department;
        this.semester = semester;
        this.sectionName = sectionName;
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public DepartmentEntity getDepartment() {
        return department;
    }

    public SemesterEntity getSemester() {
        return semester;
    }

    public String getSectionName() {
        return sectionName;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public void setSectionName(String sectionName) {
        this.sectionName = sectionName;
    }
}
