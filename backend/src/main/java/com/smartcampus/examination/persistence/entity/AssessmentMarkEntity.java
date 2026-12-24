package com.smartcampus.examination.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.examination.domain.MarkResultStatus;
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
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "assessment_marks")
public class AssessmentMarkEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private AssessmentEntity assessment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentEntity student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrollment_id")
    private StudentEnrollmentEntity enrollment;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_status", nullable = false, length = 20)
    private MarkResultStatus resultStatus;

    @Column(name = "raw_marks", precision = 6, scale = 2)
    private BigDecimal rawMarks;

    @Column(name = "original_published_marks", precision = 6, scale = 2)
    private BigDecimal originalPublishedMarks;

    @Enumerated(EnumType.STRING)
    @Column(name = "original_published_status", length = 20)
    private MarkResultStatus originalPublishedStatus;

    @Column(name = "remarks", length = 300)
    private String remarks;

    protected AssessmentMarkEntity() {
    }

    public AssessmentMarkEntity(
            UUID id,
            AssessmentEntity assessment,
            StudentEntity student,
            StudentEnrollmentEntity enrollment
    ) {
        this.id = id;
        this.assessment = assessment;
        this.student = student;
        this.enrollment = enrollment;
        this.resultStatus = MarkResultStatus.UNMARKED;
    }

    public UUID getId() { return id; }
    public AssessmentEntity getAssessment() { return assessment; }
    public StudentEntity getStudent() { return student; }
    public StudentEnrollmentEntity getEnrollment() { return enrollment; }
    public MarkResultStatus getResultStatus() { return resultStatus; }
    public BigDecimal getRawMarks() { return rawMarks; }
    public BigDecimal getOriginalPublishedMarks() { return originalPublishedMarks; }
    public MarkResultStatus getOriginalPublishedStatus() { return originalPublishedStatus; }
    public String getRemarks() { return remarks; }

    public void updateDraft(MarkResultStatus status, BigDecimal marks, String remarks) {
        if (status == MarkResultStatus.SCORED) {
            if (marks == null) {
                throw new IllegalArgumentException("Scored marks cannot be null");
            }
            this.resultStatus = MarkResultStatus.SCORED;
            this.rawMarks = marks;
        } else {
            this.resultStatus = status;
            this.rawMarks = null;
        }
        this.remarks = remarks;
    }

    public void snapshotPublished() {
        if (this.resultStatus == MarkResultStatus.UNMARKED) {
            throw new IllegalStateException("Cannot publish UNMARKED student result");
        }
        this.originalPublishedStatus = this.resultStatus;
        this.originalPublishedMarks = this.rawMarks;
    }

    public void applyAmendment(MarkResultStatus newStatus, BigDecimal newMarks, String remarks) {
        if (newStatus == MarkResultStatus.UNMARKED) {
            throw new IllegalArgumentException("Published mark cannot be reverted to UNMARKED");
        }
        if (newStatus == MarkResultStatus.SCORED) {
            if (newMarks == null) {
                throw new IllegalArgumentException("Scored marks cannot be null");
            }
            this.resultStatus = MarkResultStatus.SCORED;
            this.rawMarks = newMarks;
        } else {
            this.resultStatus = MarkResultStatus.ABSENT;
            this.rawMarks = null;
        }
        if (remarks != null) {
            this.remarks = remarks;
        }
    }
}
