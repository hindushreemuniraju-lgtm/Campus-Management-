package com.smartcampus.attendance.persistence.entity;

import com.smartcampus.attendance.domain.CorrectionRequestStatus;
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
 * JPA entity mapped to {@code attendance_correction_requests}.
 */
@Entity
@Table(name = "attendance_correction_requests")
public class AttendanceCorrectionRequestEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attendance_record_id", nullable = false)
    private AttendanceRecordEntity attendanceRecord;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentEntity student;

    @Enumerated(EnumType.STRING)
    @Column(name = "original_status", nullable = false, length = 20)
    private AttendanceStatus originalStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "requested_status", nullable = false, length = 20)
    private AttendanceStatus requestedStatus;

    @Column(name = "student_explanation", nullable = false, length = 500)
    private String studentExplanation;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_status", nullable = false, length = 20)
    private CorrectionRequestStatus requestStatus;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_teacher_id")
    private TeacherEntity reviewedByTeacher;

    @Column(name = "decision_reason", length = 500)
    private String decisionReason;

    @Column(name = "expired_at")
    private Instant expiredAt;

    protected AttendanceCorrectionRequestEntity() {
    }

    public AttendanceCorrectionRequestEntity(
            UUID id,
            AttendanceRecordEntity attendanceRecord,
            StudentEntity student,
            String studentExplanation
    ) {
        this.id = id;
        this.attendanceRecord = attendanceRecord;
        this.student = student;
        this.originalStatus = AttendanceStatus.ABSENT;
        this.requestedStatus = AttendanceStatus.PRESENT;
        this.studentExplanation = studentExplanation;
        this.requestStatus = CorrectionRequestStatus.PENDING;
    }

    public UUID getId() { return id; }
    public AttendanceRecordEntity getAttendanceRecord() { return attendanceRecord; }
    public StudentEntity getStudent() { return student; }
    public AttendanceStatus getOriginalStatus() { return originalStatus; }
    public AttendanceStatus getRequestedStatus() { return requestedStatus; }
    public String getStudentExplanation() { return studentExplanation; }
    public CorrectionRequestStatus getRequestStatus() { return requestStatus; }
    public Instant getReviewedAt() { return reviewedAt; }
    public TeacherEntity getReviewedByTeacher() { return reviewedByTeacher; }
    public String getDecisionReason() { return decisionReason; }
    public Instant getExpiredAt() { return expiredAt; }

    public void approve(TeacherEntity teacher, String reason, Instant now) {
        this.requestStatus = CorrectionRequestStatus.APPROVED;
        this.reviewedByTeacher = teacher;
        this.decisionReason = reason;
        this.reviewedAt = now;
    }

    public void reject(TeacherEntity teacher, String reason, Instant now) {
        this.requestStatus = CorrectionRequestStatus.REJECTED;
        this.reviewedByTeacher = teacher;
        this.decisionReason = reason;
        this.reviewedAt = now;
    }

    public void expire(Instant now) {
        if (this.requestStatus == CorrectionRequestStatus.PENDING) {
            this.requestStatus = CorrectionRequestStatus.EXPIRED;
            this.expiredAt = now;
        }
    }
}
