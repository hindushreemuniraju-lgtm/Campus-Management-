package com.smartcampus.common.domain;

import com.smartcampus.common.exception.InvalidAcademicEnrollmentException;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a class section (e.g., A, B, C) belonging to a department and semester.
 */
public class Section {

    private final UUID id;
    private final DepartmentCode departmentCode;
    private final UUID semesterId;
    private final String name;

    public Section(UUID id, DepartmentCode departmentCode, UUID semesterId, String name) {
        this.id = Objects.requireNonNull(id, "Section ID must not be null");
        this.departmentCode = Objects.requireNonNull(departmentCode, "Department code must not be null");
        this.semesterId = Objects.requireNonNull(semesterId, "Semester ID must not be null");
        if (name == null || name.trim().isEmpty() || name.trim().length() > 10) {
            throw new InvalidAcademicEnrollmentException("Section name must be 1-10 characters");
        }
        this.name = name.trim().toUpperCase();
    }

    public UUID getId() {
        return id;
    }

    public DepartmentCode getDepartmentCode() {
        return departmentCode;
    }

    public UUID getSemesterId() {
        return semesterId;
    }

    public String getName() {
        return name;
    }
}
