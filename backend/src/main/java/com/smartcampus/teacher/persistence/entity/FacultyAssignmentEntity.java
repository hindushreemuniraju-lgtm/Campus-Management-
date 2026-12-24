package com.smartcampus.teacher.persistence.entity;

import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

/**
 * JPA entity mapped to {@code faculty_assignments}.
 * Enables object-level authorization for assigned classes in later phases.
 */
@Entity
@Table(name = "faculty_assignments")
public class FacultyAssignmentEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private TeacherEntity teacher;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private SubjectEntity subject;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private DepartmentEntity department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private SectionEntity section;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false)
    private AcademicYearEntity academicYear;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected FacultyAssignmentEntity() {
    }

    public FacultyAssignmentEntity(
            UUID id,
            TeacherEntity teacher,
            SubjectEntity subject,
            DepartmentEntity department,
            SectionEntity section,
            AcademicYearEntity academicYear,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            boolean active
    ) {
        this.id = id;
        this.teacher = teacher;
        this.subject = subject;
        this.department = department;
        this.section = section;
        this.academicYear = academicYear;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public TeacherEntity getTeacher() {
        return teacher;
    }

    public SubjectEntity getSubject() {
        return subject;
    }

    public DepartmentEntity getDepartment() {
        return department;
    }

    public SectionEntity getSection() {
        return section;
    }

    public AcademicYearEntity getAcademicYear() {
        return academicYear;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate(LocalDate endDate) {
        this.active = false;
        this.effectiveTo = endDate;
    }
}
