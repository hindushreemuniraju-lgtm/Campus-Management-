package com.smartcampus.common.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * JPA entity mapped to {@code semesters}.
 */
@Entity
@Table(name = "semesters")
public class SemesterEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false)
    private AcademicYearEntity academicYear;

    @Column(name = "semester_number", nullable = false)
    private short semesterNumber;

    @Embedded
    private AcademicPeriodEmbeddable period;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected SemesterEntity() {
    }

    public SemesterEntity(
            UUID id,
            AcademicYearEntity academicYear,
            short semesterNumber,
            AcademicPeriodEmbeddable period,
            boolean active
    ) {
        this.id = id;
        this.academicYear = academicYear;
        this.semesterNumber = semesterNumber;
        this.period = period;
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public AcademicYearEntity getAcademicYear() {
        return academicYear;
    }

    public short getSemesterNumber() {
        return semesterNumber;
    }

    public AcademicPeriodEmbeddable getPeriod() {
        return period;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
