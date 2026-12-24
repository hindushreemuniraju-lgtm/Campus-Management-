package com.smartcampus.examination.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.examination.domain.MarkResultStatus;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "marks_amendment_audit")
public class MarksAmendmentAuditEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private AssessmentEntity assessment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_mark_id", nullable = false)
    private AssessmentMarkEntity assessmentMark;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentEntity student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private TeacherEntity teacher;

    @Column(name = "previous_marks", precision = 6, scale = 2)
    private BigDecimal previousMarks;

    @Column(name = "new_marks", precision = 6, scale = 2)
    private BigDecimal newMarks;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", nullable = false, length = 20)
    private MarkResultStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 20)
    private MarkResultStatus newStatus;

    @Column(name = "amendment_reason", nullable = false, length = 500)
    private String amendmentReason;

    @Column(name = "amended_by", nullable = false, length = 64)
    private String amendedBy;

    @Column(name = "amended_at", nullable = false)
    private Instant amendedAt;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    protected MarksAmendmentAuditEntity() {
    }

    public MarksAmendmentAuditEntity(
            UUID id,
            AssessmentEntity assessment,
            AssessmentMarkEntity assessmentMark,
            StudentEntity student,
            TeacherEntity teacher,
            BigDecimal previousMarks,
            BigDecimal newMarks,
            MarkResultStatus previousStatus,
            MarkResultStatus newStatus,
            String amendmentReason,
            String amendedBy,
            Instant amendedAt,
            String correlationId
    ) {
        this.id = id;
        this.assessment = assessment;
        this.assessmentMark = assessmentMark;
        this.student = student;
        this.teacher = teacher;
        this.previousMarks = previousMarks;
        this.newMarks = newMarks;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.amendmentReason = amendmentReason;
        this.amendedBy = amendedBy;
        this.amendedAt = amendedAt;
        this.correlationId = correlationId;
    }

    public UUID getId() { return id; }
    public AssessmentEntity getAssessment() { return assessment; }
    public AssessmentMarkEntity getAssessmentMark() { return assessmentMark; }
    public StudentEntity getStudent() { return student; }
    public TeacherEntity getTeacher() { return teacher; }
    public BigDecimal getPreviousMarks() { return previousMarks; }
    public BigDecimal getNewMarks() { return newMarks; }
    public MarkResultStatus getPreviousStatus() { return previousStatus; }
    public MarkResultStatus getNewStatus() { return newStatus; }
    public String getAmendmentReason() { return amendmentReason; }
    public String getAmendedBy() { return amendedBy; }
    public Instant getAmendedAt() { return amendedAt; }
    public String getCorrelationId() { return correlationId; }
}
