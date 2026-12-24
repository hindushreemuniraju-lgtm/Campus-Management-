package com.smartcampus.student.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Explicit association entity linking students and parents/guardians with relationship metadata.
 */
@Entity
@Table(name = "student_parents")
public class StudentParentEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentEntity student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "parent_id", nullable = false)
    private ParentEntity parent;

    @Column(name = "relationship_type", nullable = false, length = 30)
    private String relationshipType;

    @Column(name = "primary_contact", nullable = false)
    private boolean primaryContact;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected StudentParentEntity() {
    }

    public StudentParentEntity(
            UUID id,
            StudentEntity student,
            ParentEntity parent,
            String relationshipType,
            boolean primaryContact,
            Instant createdAt
    ) {
        this.id = id;
        this.student = student;
        this.parent = parent;
        this.relationshipType = relationshipType;
        this.primaryContact = primaryContact;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public StudentEntity getStudent() {
        return student;
    }

    public ParentEntity getParent() {
        return parent;
    }

    public String getRelationshipType() {
        return relationshipType;
    }

    public boolean isPrimaryContact() {
        return primaryContact;
    }
}
