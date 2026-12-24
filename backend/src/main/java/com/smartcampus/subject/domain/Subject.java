package com.smartcampus.subject.domain;

import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.exception.InvalidSubjectException;
import java.util.Objects;
import java.util.UUID;

/**
 * Academic subject domain model.
 * Subjects are decoupled from single sections/semesters so they can be reused across curricula.
 */
public class Subject {

    private final UUID id;
    private final SubjectCode code;
    private String name;
    private int credits;
    private SubjectType type;
    private boolean active;

    public Subject(UUID id, SubjectCode code, String name, int credits, SubjectType type, boolean active) {
        this.id = Objects.requireNonNull(id, "Subject ID must not be null");
        this.code = Objects.requireNonNull(code, "Subject code must not be null");
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidSubjectException("Subject name must not be blank");
        }
        if (credits < 0 || credits > 10) {
            throw new InvalidSubjectException("Subject credits must be between 0 and 10");
        }
        this.name = name.trim();
        this.credits = credits;
        this.type = Objects.requireNonNull(type, "Subject type must not be null");
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public SubjectCode getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public int getCredits() {
        return credits;
    }

    public SubjectType getType() {
        return type;
    }

    public boolean isActive() {
        return active;
    }
}
