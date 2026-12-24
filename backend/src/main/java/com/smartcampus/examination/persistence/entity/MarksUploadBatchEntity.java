package com.smartcampus.examination.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.examination.domain.MarksUploadBatchStatus;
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

@Entity
@Table(name = "marks_upload_batches")
public class MarksUploadBatchEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private AssessmentEntity assessment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by_teacher_id", nullable = false)
    private TeacherEntity uploadedByTeacher;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "total_rows", nullable = false)
    private int totalRows;

    @Column(name = "valid_rows", nullable = false)
    private int validRows;

    @Column(name = "invalid_rows", nullable = false)
    private int invalidRows;

    @Column(name = "preview_payload", nullable = false, columnDefinition = "TEXT")
    private String previewPayload;

    @Enumerated(EnumType.STRING)
    @Column(name = "batch_status", nullable = false, length = 20)
    private MarksUploadBatchStatus batchStatus;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    protected MarksUploadBatchEntity() {
    }

    public MarksUploadBatchEntity(
            UUID id,
            AssessmentEntity assessment,
            TeacherEntity uploadedByTeacher,
            String originalFilename,
            int totalRows,
            int validRows,
            int invalidRows,
            String previewPayload,
            Instant expiresAt
    ) {
        this.id = id;
        this.assessment = assessment;
        this.uploadedByTeacher = uploadedByTeacher;
        this.originalFilename = originalFilename;
        this.totalRows = totalRows;
        this.validRows = validRows;
        this.invalidRows = invalidRows;
        this.previewPayload = previewPayload;
        this.batchStatus = MarksUploadBatchStatus.PREVIEWED;
        this.expiresAt = expiresAt;
    }

    public UUID getId() { return id; }
    public AssessmentEntity getAssessment() { return assessment; }
    public TeacherEntity getUploadedByTeacher() { return uploadedByTeacher; }
    public String getOriginalFilename() { return originalFilename; }
    public int getTotalRows() { return totalRows; }
    public int getValidRows() { return validRows; }
    public int getInvalidRows() { return invalidRows; }
    public String getPreviewPayload() { return previewPayload; }
    public MarksUploadBatchStatus getBatchStatus() { return batchStatus; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getConfirmedAt() { return confirmedAt; }

    public void confirm(Instant now) {
        this.batchStatus = MarksUploadBatchStatus.CONFIRMED;
        this.confirmedAt = now;
    }

    public void markExpired() {
        this.batchStatus = MarksUploadBatchStatus.EXPIRED;
    }
}
