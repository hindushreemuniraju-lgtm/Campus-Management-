package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.timetable.domain.UploadBatchStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity mapped to {@code timetable_upload_batches}.
 */
@Entity
@Table(name = "timetable_upload_batches")
public class TimetableUploadBatchEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "uploaded_by", nullable = false, length = 64)
    private String uploadedBy;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    @Column(name = "total_rows", nullable = false)
    private int totalRows;

    @Column(name = "valid_rows", nullable = false)
    private int validRows;

    @Column(name = "invalid_rows", nullable = false)
    private int invalidRows;

    @Enumerated(EnumType.STRING)
    @Column(name = "batch_status", nullable = false, length = 30)
    private UploadBatchStatus batchStatus;

    @Column(name = "validation_summary", columnDefinition = "TEXT")
    private String validationSummary;

    @Column(name = "timetable_version_id")
    private UUID timetableVersionId;

    protected TimetableUploadBatchEntity() {
    }

    public TimetableUploadBatchEntity(
            UUID id,
            String originalFilename,
            String uploadedBy,
            Instant uploadedAt,
            int totalRows,
            int validRows,
            int invalidRows,
            UploadBatchStatus batchStatus,
            String validationSummary,
            UUID timetableVersionId
    ) {
        this.id = id;
        this.originalFilename = originalFilename;
        this.uploadedBy = uploadedBy;
        this.uploadedAt = uploadedAt;
        this.totalRows = totalRows;
        this.validRows = validRows;
        this.invalidRows = invalidRows;
        this.batchStatus = batchStatus;
        this.validationSummary = validationSummary;
        this.timetableVersionId = timetableVersionId;
    }

    public UUID getId() { return id; }
    public String getOriginalFilename() { return originalFilename; }
    public String getUploadedBy() { return uploadedBy; }
    public Instant getUploadedAt() { return uploadedAt; }
    public int getTotalRows() { return totalRows; }
    public int getValidRows() { return validRows; }
    public int getInvalidRows() { return invalidRows; }
    public UploadBatchStatus getBatchStatus() { return batchStatus; }
    public String getValidationSummary() { return validationSummary; }
    public UUID getTimetableVersionId() { return timetableVersionId; }

    public void markConfirmed(UUID timetableVersionId, String summary) {
        this.batchStatus = UploadBatchStatus.CONFIRMED;
        this.timetableVersionId = timetableVersionId;
        this.validationSummary = summary;
    }

    public void clearTimetableVersionLink() {
        this.timetableVersionId = null;
    }
}
