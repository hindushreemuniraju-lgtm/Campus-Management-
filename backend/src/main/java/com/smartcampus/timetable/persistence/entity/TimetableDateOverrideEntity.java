package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "timetable_date_overrides")
public class TimetableDateOverrideEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "adjustment_request_id", nullable = false)
    private ClassAdjustmentRequestEntity adjustmentRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "original_entry_id", nullable = false)
    private TimetableEntryEntity originalEntry;

    @Column(name = "override_date", nullable = false)
    private LocalDate overrideDate;

    @Column(name = "override_type", nullable = false, length = 40)
    private String overrideType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "effective_teacher_id", nullable = false)
    private TeacherEntity effectiveTeacher;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "effective_subject_id", nullable = false)
    private SubjectEntity effectiveSubject;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "effective_faculty_assignment_id")
    private FacultyAssignmentEntity effectiveFacultyAssignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "effective_period_id", nullable = false)
    private PeriodConfigurationEntity effectivePeriod;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "effective_classroom_id", nullable = false)
    private ClassroomEntity effectiveClassroom;

    @Column(name = "effective_start_time", nullable = false)
    private LocalTime effectiveStartTime;

    @Column(name = "effective_end_time", nullable = false)
    private LocalTime effectiveEndTime;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TimetableDateOverrideEntity() {
    }

    public TimetableDateOverrideEntity(
            UUID id,
            ClassAdjustmentRequestEntity adjustmentRequest,
            TimetableEntryEntity originalEntry,
            LocalDate overrideDate,
            String overrideType,
            TeacherEntity effectiveTeacher,
            SubjectEntity effectiveSubject,
            FacultyAssignmentEntity effectiveFacultyAssignment,
            PeriodConfigurationEntity effectivePeriod,
            ClassroomEntity effectiveClassroom,
            LocalTime effectiveStartTime,
            LocalTime effectiveEndTime,
            Instant createdAt
    ) {
        this.id = id;
        this.adjustmentRequest = adjustmentRequest;
        this.originalEntry = originalEntry;
        this.overrideDate = overrideDate;
        this.overrideType = overrideType;
        this.effectiveTeacher = effectiveTeacher;
        this.effectiveSubject = effectiveSubject;
        this.effectiveFacultyAssignment = effectiveFacultyAssignment;
        this.effectivePeriod = effectivePeriod;
        this.effectiveClassroom = effectiveClassroom;
        this.effectiveStartTime = effectiveStartTime;
        this.effectiveEndTime = effectiveEndTime;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public ClassAdjustmentRequestEntity getAdjustmentRequest() { return adjustmentRequest; }
    public TimetableEntryEntity getOriginalEntry() { return originalEntry; }
    public LocalDate getOverrideDate() { return overrideDate; }
    public String getOverrideType() { return overrideType; }
    public TeacherEntity getEffectiveTeacher() { return effectiveTeacher; }
    public SubjectEntity getEffectiveSubject() { return effectiveSubject; }
    public FacultyAssignmentEntity getEffectiveFacultyAssignment() { return effectiveFacultyAssignment; }
    public PeriodConfigurationEntity getEffectivePeriod() { return effectivePeriod; }
    public ClassroomEntity getEffectiveClassroom() { return effectiveClassroom; }
    public LocalTime getEffectiveStartTime() { return effectiveStartTime; }
    public LocalTime getEffectiveEndTime() { return effectiveEndTime; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
}
