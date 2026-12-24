package com.smartcampus.student.domain;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.exception.InvalidAcademicEnrollmentException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Links a student to a department, semester, and section for a specific academic year.
 * Preserves historical enrollments across student promotions.
 */
public class StudentEnrollment {

    private final UUID id;
    private final StudentUsn studentUsn;
    private final DepartmentCode departmentCode;
    private final UUID academicYearId;
    private final UUID semesterId;
    private final UUID sectionId;
    private final LocalDate enrolledOn;
    private boolean active;

    public StudentEnrollment(
            UUID id,
            StudentUsn studentUsn,
            DepartmentCode departmentCode,
            UUID academicYearId,
            UUID semesterId,
            UUID sectionId,
            LocalDate enrolledOn,
            boolean active
    ) {
        this.id = Objects.requireNonNull(id, "Enrollment ID must not be null");
        this.studentUsn = Objects.requireNonNull(studentUsn, "Student USN must not be null");
        this.departmentCode = Objects.requireNonNull(departmentCode, "Department code must not be null");
        this.academicYearId = Objects.requireNonNull(academicYearId, "Academic year ID must not be null");
        this.semesterId = Objects.requireNonNull(semesterId, "Semester ID must not be null");
        this.sectionId = Objects.requireNonNull(sectionId, "Section ID must not be null");
        if (enrolledOn == null) {
            throw new InvalidAcademicEnrollmentException("Enrollment date must not be null");
        }
        this.enrolledOn = enrolledOn;
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public StudentUsn getStudentUsn() {
        return studentUsn;
    }

    public DepartmentCode getDepartmentCode() {
        return departmentCode;
    }

    public UUID getAcademicYearId() {
        return academicYearId;
    }

    public UUID getSemesterId() {
        return semesterId;
    }

    public UUID getSectionId() {
        return sectionId;
    }

    public LocalDate getEnrolledOn() {
        return enrolledOn;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        this.active = false;
    }
}
