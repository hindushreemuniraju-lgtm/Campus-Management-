package com.smartcampus.teacher.domain;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.Person;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.common.domain.UserRole;
import java.util.Objects;
import java.util.UUID;

/**
 * Faculty/lecturer domain model.
 * Teaching assignments are modeled separately via {@link FacultyAssignment}
 * so a lecturer can teach multiple subjects and sections.
 */
public class Teacher extends Person {

    private final FacultyId facultyId;
    private final DepartmentCode departmentCode;
    private String designation;
    private TeacherStatus status;

    public Teacher(
            UUID id,
            FacultyId facultyId,
            String firstName,
            String lastName,
            EmailAddress email,
            String mobileNumber,
            DepartmentCode departmentCode,
            String designation,
            TeacherStatus status
    ) {
        super(id, firstName, lastName, email, mobileNumber);
        this.facultyId = Objects.requireNonNull(facultyId, "Faculty ID must not be null");
        this.departmentCode = Objects.requireNonNull(departmentCode, "Department code must not be null");
        if (designation == null || designation.trim().isEmpty()) {
            throw new IllegalArgumentException("Designation must not be blank");
        }
        this.designation = designation.trim();
        this.status = Objects.requireNonNull(status, "Teacher status must not be null");
    }

    public FacultyId getFacultyId() {
        return facultyId;
    }

    public DepartmentCode getDepartmentCode() {
        return departmentCode;
    }

    public String getDesignation() {
        return designation;
    }

    public TeacherStatus getStatus() {
        return status;
    }

    public void updateDesignation(String designation) {
        if (designation == null || designation.trim().isEmpty()) {
            throw new IllegalArgumentException("Designation must not be blank");
        }
        this.designation = designation.trim();
    }

    public void changeStatus(TeacherStatus status) {
        this.status = Objects.requireNonNull(status, "Teacher status must not be null");
    }

    @Override
    public UserRole getRole() {
        return UserRole.TEACHER;
    }
}
