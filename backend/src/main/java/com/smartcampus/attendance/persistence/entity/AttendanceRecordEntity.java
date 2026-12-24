package com.smartcampus.attendance.persistence.entity;

import com.smartcampus.common.domain.AttendanceStatus;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.entity.StudentEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity mapped to {@code attendance_records}.
 * Preserves {@code originalStatus} alongside {@code currentStatus} for Phase 8 auditability.
 */
@Entity
@Table(name = "attendance_records")
public class AttendanceRecordEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attendance_session_id", nullable = false)
    private AttendanceSessionEntity session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentEntity student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrollment_id")
    private StudentEnrollmentEntity enrollment;

    @Enumerated(EnumType.STRING)
    @Column(name = "original_status", length = 20)
    private AttendanceStatus originalStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_status", length = 20)
    private AttendanceStatus currentStatus;

    @Column(name = "original_marked_at")
    private Instant originalMarkedAt;

    protected AttendanceRecordEntity() {
    }

    public AttendanceRecordEntity(
            UUID id,
            AttendanceSessionEntity session,
            StudentEntity student,
            StudentEnrollmentEntity enrollment
    ) {
        this.id = id;
        this.session = session;
        this.student = student;
        this.enrollment = enrollment;
    }

    public UUID getId() { return id; }
    public AttendanceSessionEntity getSession() { return session; }
    public StudentEntity getStudent() { return student; }
    public StudentEnrollmentEntity getEnrollment() { return enrollment; }
    public AttendanceStatus getOriginalStatus() { return originalStatus; }
    public AttendanceStatus getCurrentStatus() { return currentStatus; }
    public Instant getOriginalMarkedAt() { return originalMarkedAt; }

    public void setDraftStatus(AttendanceStatus status, Instant markedAt) {
        this.originalStatus = status;
        this.currentStatus = status;
        if (this.originalMarkedAt == null && status != null) {
            this.originalMarkedAt = markedAt;
        }
    }

    public void applyApprovedCorrection() {
        if (this.currentStatus != AttendanceStatus.ABSENT) {
            throw new IllegalStateException("Only ABSENT attendance records can be corrected to PRESENT");
        }
        this.currentStatus = AttendanceStatus.PRESENT;
    }
}
