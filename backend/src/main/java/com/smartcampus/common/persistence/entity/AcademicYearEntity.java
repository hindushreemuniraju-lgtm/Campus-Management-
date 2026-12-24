package com.smartcampus.common.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * JPA entity mapped to {@code academic_years}.
 */
@Entity
@Table(name = "academic_years")
public class AcademicYearEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "year_label", nullable = false, unique = true, length = 20)
    private String yearLabel;

    @Embedded
    private AcademicPeriodEmbeddable period;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected AcademicYearEntity() {
    }

    public AcademicYearEntity(UUID id, String yearLabel, AcademicPeriodEmbeddable period, boolean active) {
        this.id = id;
        this.yearLabel = yearLabel;
        this.period = period;
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public String getYearLabel() {
        return yearLabel;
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
