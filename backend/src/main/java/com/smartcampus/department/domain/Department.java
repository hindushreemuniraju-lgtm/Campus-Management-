package com.smartcampus.department.domain;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.exception.InvalidSubjectException;
import java.util.Objects;
import java.util.UUID;

/**
 * Academic department domain model (e.g., Computer Science & Engineering).
 */
public class Department {

    private final UUID id;
    private final DepartmentCode code;
    private String name;
    private boolean active;

    public Department(UUID id, DepartmentCode code, String name, boolean active) {
        this.id = Objects.requireNonNull(id, "Department ID must not be null");
        this.code = Objects.requireNonNull(code, "Department code must not be null");
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidSubjectException("Department name must not be blank");
        }
        this.name = name.trim();
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public DepartmentCode getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public void rename(String newName) {
        if (newName == null || newName.trim().isEmpty()) {
            throw new InvalidSubjectException("Department name must not be blank");
        }
        this.name = newName.trim();
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
