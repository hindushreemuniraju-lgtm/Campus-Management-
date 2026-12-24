package com.smartcampus.attendance.persistence.entity;

import com.smartcampus.attendance.domain.CorrectionOrigin;
import com.smartcampus.common.domain.AttendanceStatus;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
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
 * Append-only JPA entity mapped to {@code attendance_correction_audit}.
 */
@Entity
@Table(name = "attendance_correction_audit")
public class AttendanceCorrectionAuditEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attendance_record_id", nullable = false, unique = true)
    private AttendanceRecordEntity attendanceRecord;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attendance_session_id", nullable = false)
    private AttendanceSessionEntity attendanceSession;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "correction_request_id")
    private AttendanceCorrectionRequestEntity correctionRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentEntity student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private TeacherEntity teacher;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", nullable = false, length = 20)
    private AttendanceStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 20)
    private AttendanceStatus newStatus;

    @Column(name = "original_submitted_at", nullable = false)
    private Instant originalSubmittedAt;

    @Column(name = "correction_deadline_at", nullable = false)
    private Instant correctionDeadlineAt;

    @Column(name = "corrected_at", nullable = false)
    private Instant correctedAt;

    @Column(name = "correction_reason", nullable = false, length = 500)
    private String correctionReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "correction_origin", nullable = false, length = 30)
    private CorrectionOrigin correctionOrigin;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    protected AttendanceCorrectionAuditEntity() {
    }

    public AttendanceCorrectionAuditEntity(
            UUID id,
            AttendanceRecordEntity attendanceRecord,
            AttendanceSessionEntity attendanceSession,
            AttendanceCorrectionRequestEntity correctionRequest,
            StudentEntity student,
            TeacherEntity teacher,
            Instant originalSubmittedAt,
            Instant correctionDeadlineAt,
            Instant correctedAt,
            String correctionReason,
            CorrectionOrigin correctionOrigin,
            String correlationId
    ) {
        this.id = id;
        this.attendanceRecord = attendanceRecord;
        this.attendanceSession = attendanceSession;
        this.correctionRequest = correctionRequest;
        this.student = student;
        this.teacher = teacher;
        this.previousStatus = AttendanceStatus.ABSENT;
        this.newStatus = AttendanceStatus.PRESENT;
        this.originalSubmittedAt = originalSubmittedAt;
        this.correctionDeadlineAt = correctionDeadlineAt;
        this.correctedAt = correctedAt;
        this.correctionReason = correctionReason;
        this.correctionOrigin = correctionOrigin;
        this.correlationId = correlationId;
    }

    public UUID getId() { return id; }
    public AttendanceRecordEntity getAttendanceRecord() { return attendanceRecord; }
    public AttendanceSessionEntity getAttendanceSession() { return attendanceSession; }
    public AttendanceCorrectionRequestEntity getCorrectionRequest() { return correctionRequest; }
    public StudentEntity getStudent() { return student; }
    public TeacherEntity getTeacher() { return teacher; }
    public AttendanceStatus getPreviousStatus() { return previousStatus; }
    public AttendanceStatus getNewStatus() { return newStatus; }
    public Instant getOriginalSubmittedAt() { return originalSubmittedAt; }
    public Instant getCorrectionDeadlineAt() { return correctionDeadlineAt; }
    public Instant getCorrectedAt() { return correctedAt; }
    public String getCorrectionReason() { return correctionReason; }
    public CorrectionOrigin getCorrectionOrigin() { return correctionOrigin; }
    public String getCorrelationId() { return correlationId; }
}
