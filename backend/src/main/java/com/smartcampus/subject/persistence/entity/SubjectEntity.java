package com.smartcampus.subject.persistence.entity;

import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.persistence.converter.SubjectCodeConverter;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * JPA entity mapped to {@code subjects}.
 */
@Entity
@Table(name = "subjects")
public class SubjectEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Convert(converter = SubjectCodeConverter.class)
    @Column(name = "subject_code", nullable = false, unique = true, length = 12)
    private SubjectCode code;

    @Column(name = "subject_name", nullable = false, length = 150)
    private String name;

    @Column(name = "credits", nullable = false)
    private short credits;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 20)
    private SubjectType subjectType;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected SubjectEntity() {
    }

    public SubjectEntity(
            UUID id,
            SubjectCode code,
            String name,
            short credits,
            SubjectType subjectType,
            boolean active
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.credits = credits;
        this.subjectType = subjectType;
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

    public short getCredits() {
        return credits;
    }

    public SubjectType getSubjectType() {
        return subjectType;
    }

    public boolean isActive() {
        return active;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setCredits(short credits) {
        this.credits = credits;
    }

    public void setSubjectType(SubjectType subjectType) {
        this.subjectType = subjectType;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
