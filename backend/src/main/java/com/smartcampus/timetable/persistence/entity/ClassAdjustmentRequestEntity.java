package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.timetable.domain.AdjustmentApprovalMode;
import com.smartcampus.timetable.domain.AdjustmentStatus;
import com.smartcampus.timetable.domain.AdjustmentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "class_adjustment_requests")
public class ClassAdjustmentRequestEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_type", nullable = false, length = 40)
    private AdjustmentType adjustmentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_status", nullable = false, length = 30)
    private AdjustmentStatus requestStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_mode", nullable = false, length = 40)
    private AdjustmentApprovalMode approvalMode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requesting_teacher_id", nullable = false)
    private TeacherEntity requestingTeacher;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiving_teacher_id", nullable = false)
    private TeacherEntity receivingTeacher;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_entry_id", nullable = false)
    private TimetableEntryEntity sourceEntry;

    @Column(name = "source_date", nullable = false)
    private LocalDate sourceDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_entry_id")
    private TimetableEntryEntity targetEntry;

    @Column(name = "target_date")
    private LocalDate targetDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proposed_period_id")
    private PeriodConfigurationEntity proposedPeriod;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proposed_subject_id")
    private SubjectEntity proposedSubject;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proposed_classroom_id")
    private ClassroomEntity proposedClassroom;

    @Column(name = "span_periods", nullable = false)
    private int spanPeriods = 1;

    @Column(nullable = false)
    private String reason;

    @Column(name = "requesting_consented", nullable = false)
    private boolean requestingConsented = true;

    @Column(name = "receiving_consented", nullable = false)
    private boolean receivingConsented;

    @Column(name = "admin_approved", nullable = false)
    private boolean adminApproved;

    @Column(name = "admin_reviewed_by", length = 64)
    private String adminReviewedBy;

    @Column(name = "admin_reviewed_at")
    private Instant adminReviewedAt;

    @Column(name = "admin_directed", nullable = false)
    private boolean adminDirected;

    @Column(name = "decision_note")
    private String decisionNote;

    @Column(name = "conflict_reason")
    private String conflictReason;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ClassAdjustmentRequestEntity() {
    }

    public ClassAdjustmentRequestEntity(
            UUID id,
            AdjustmentType adjustmentType,
            AdjustmentStatus requestStatus,
            AdjustmentApprovalMode approvalMode,
            TeacherEntity requestingTeacher,
            TeacherEntity receivingTeacher,
            TimetableEntryEntity sourceEntry,
            LocalDate sourceDate,
            TimetableEntryEntity targetEntry,
            LocalDate targetDate,
            PeriodConfigurationEntity proposedPeriod,
            SubjectEntity proposedSubject,
            ClassroomEntity proposedClassroom,
            int spanPeriods,
            String reason,
            boolean requestingConsented,
            boolean receivingConsented,
            boolean adminDirected,
            Instant expiresAt,
            String createdBy,
            Instant now
    ) {
        this.id = id;
        this.adjustmentType = adjustmentType;
        this.requestStatus = requestStatus;
        this.approvalMode = approvalMode;
        this.requestingTeacher = requestingTeacher;
        this.receivingTeacher = receivingTeacher;
        this.sourceEntry = sourceEntry;
        this.sourceDate = sourceDate;
        this.targetEntry = targetEntry;
        this.targetDate = targetDate;
        this.proposedPeriod = proposedPeriod;
        this.proposedSubject = proposedSubject;
        this.proposedClassroom = proposedClassroom;
        this.spanPeriods = Math.max(1, spanPeriods);
        this.reason = reason;
        this.requestingConsented = requestingConsented;
        this.receivingConsented = receivingConsented;
        this.adminDirected = adminDirected;
        this.expiresAt = expiresAt;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public AdjustmentType getAdjustmentType() { return adjustmentType; }
    public AdjustmentStatus getRequestStatus() { return requestStatus; }
    public void setRequestStatus(AdjustmentStatus requestStatus) { this.requestStatus = requestStatus; }
    public AdjustmentApprovalMode getApprovalMode() { return approvalMode; }
    public TeacherEntity getRequestingTeacher() { return requestingTeacher; }
    public TeacherEntity getReceivingTeacher() { return receivingTeacher; }
    public TimetableEntryEntity getSourceEntry() { return sourceEntry; }
    public LocalDate getSourceDate() { return sourceDate; }
    public TimetableEntryEntity getTargetEntry() { return targetEntry; }
    public LocalDate getTargetDate() { return targetDate; }
    public PeriodConfigurationEntity getProposedPeriod() { return proposedPeriod; }
    public SubjectEntity getProposedSubject() { return proposedSubject; }
    public ClassroomEntity getProposedClassroom() { return proposedClassroom; }
    public int getSpanPeriods() { return spanPeriods; }
    public String getReason() { return reason; }
    public boolean isRequestingConsented() { return requestingConsented; }
    public void setRequestingConsented(boolean requestingConsented) { this.requestingConsented = requestingConsented; }
    public boolean isReceivingConsented() { return receivingConsented; }
    public void setReceivingConsented(boolean receivingConsented) { this.receivingConsented = receivingConsented; }
    public boolean isAdminApproved() { return adminApproved; }
    public void setAdminApproved(boolean adminApproved) { this.adminApproved = adminApproved; }
    public String getAdminReviewedBy() { return adminReviewedBy; }
    public void setAdminReviewedBy(String adminReviewedBy) { this.adminReviewedBy = adminReviewedBy; }
    public Instant getAdminReviewedAt() { return adminReviewedAt; }
    public void setAdminReviewedAt(Instant adminReviewedAt) { this.adminReviewedAt = adminReviewedAt; }
    public boolean isAdminDirected() { return adminDirected; }
    public String getDecisionNote() { return decisionNote; }
    public void setDecisionNote(String decisionNote) { this.decisionNote = decisionNote; }
    public String getConflictReason() { return conflictReason; }
    public void setConflictReason(String conflictReason) { this.conflictReason = conflictReason; }
    public Instant getExpiresAt() { return expiresAt; }
    public Long getVersion() { return version; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
