package com.smartcampus.student.persistence.entity;

import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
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
 * Historical student enrollment record linking a student to a department,
 * academic year, semester, and section.
 */
@Entity
@Table(name = "student_enrollments")
public class StudentEnrollmentEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentEntity student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private DepartmentEntity department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false)
    private AcademicYearEntity academicYear;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    private SemesterEntity semester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private SectionEntity section;

    @Column(name = "enrolled_on", nullable = false)
    private LocalDate enrolledOn;

    @Column(name = "ended_on")
    private LocalDate endedOn;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected StudentEnrollmentEntity() {
    }

    public StudentEnrollmentEntity(
            UUID id,
            StudentEntity student,
            DepartmentEntity department,
            AcademicYearEntity academicYear,
            SemesterEntity semester,
            SectionEntity section,
            LocalDate enrolledOn,
            LocalDate endedOn,
            boolean active
    ) {
        this.id = id;
        this.student = student;
        this.department = department;
        this.academicYear = academicYear;
        this.semester = semester;
        this.section = section;
        this.enrolledOn = enrolledOn;
        this.endedOn = endedOn;
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public StudentEntity getStudent() {
        return student;
    }

    public DepartmentEntity getDepartment() {
        return department;
    }

    public AcademicYearEntity getAcademicYear() {
        return academicYear;
    }

    public SemesterEntity getSemester() {
        return semester;
    }

    public SectionEntity getSection() {
        return section;
    }

    public LocalDate getEnrolledOn() {
        return enrolledOn;
    }

    public LocalDate getEndedOn() {
        return endedOn;
    }

    public boolean isActive() {
        return active;
    }

    public void closeEnrollment(LocalDate endDate) {
        this.active = false;
        this.endedOn = endDate;
    }
}
