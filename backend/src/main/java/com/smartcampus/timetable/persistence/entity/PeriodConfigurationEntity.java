package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.timetable.domain.PeriodType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;
import java.util.UUID;

/**
 * JPA entity mapped to {@code period_configurations}.
 */
@Entity
@Table(name = "period_configurations")
public class PeriodConfigurationEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "period_number", nullable = false, unique = true)
    private int periodNumber;

    @Column(name = "label", nullable = false, length = 60)
    private String label;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_type", nullable = false, length = 20)
    private PeriodType periodType;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected PeriodConfigurationEntity() {
    }

    public PeriodConfigurationEntity(
            UUID id,
            int periodNumber,
            String label,
            LocalTime startTime,
            LocalTime endTime,
            PeriodType periodType,
            int displayOrder,
            boolean active
    ) {
        this.id = id;
        this.periodNumber = periodNumber;
        this.label = label.trim();
        this.startTime = startTime;
        this.endTime = endTime;
        this.periodType = periodType;
        this.displayOrder = displayOrder;
        this.active = active;
    }

    public UUID getId() { return id; }
    public int getPeriodNumber() { return periodNumber; }
    public String getLabel() { return label; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public PeriodType getPeriodType() { return periodType; }
    public int getDisplayOrder() { return displayOrder; }
    public boolean isActive() { return active; }

    public void update(String label, LocalTime startTime, LocalTime endTime, PeriodType periodType, Integer displayOrder, Boolean active) {
        if (label != null && !label.isBlank()) this.label = label.trim();
        if (startTime != null) this.startTime = startTime;
        if (endTime != null) this.endTime = endTime;
        if (periodType != null) this.periodType = periodType;
        if (displayOrder != null && displayOrder > 0) this.displayOrder = displayOrder;
        if (active != null) this.active = active;
    }
}
