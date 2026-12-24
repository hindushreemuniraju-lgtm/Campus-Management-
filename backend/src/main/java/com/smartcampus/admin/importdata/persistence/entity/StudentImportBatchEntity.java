package com.smartcampus.admin.importdata.persistence.entity;

import com.smartcampus.admin.importdata.domain.ImportBatchStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "student_import_batches")
public class StudentImportBatchEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "uploaded_by_user_id", nullable = false)
    private UUID uploadedByUserId;

    @Column(name = "filename", nullable = false, length = 200)
    private String filename;

    @Column(name = "total_rows", nullable = false)
    private int totalRows;

    @Column(name = "valid_rows", nullable = false)
    private int validRows;

    @Column(name = "invalid_rows", nullable = false)
    private int invalidRows;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ImportBatchStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "committed_at")
    private Instant committedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected StudentImportBatchEntity() {
    }

    public StudentImportBatchEntity(
            UUID id,
            UUID uploadedByUserId,
            String filename,
            int totalRows,
            int validRows,
            int invalidRows,
            ImportBatchStatus status,
            Instant expiresAt,
            Instant createdAt
    ) {
        this.id = id;
        this.uploadedByUserId = uploadedByUserId;
        this.filename = filename;
        this.totalRows = totalRows;
        this.validRows = validRows;
        this.invalidRows = invalidRows;
        this.status = status;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUploadedByUserId() { return uploadedByUserId; }
    public String getFilename() { return filename; }
    public int getTotalRows() { return totalRows; }
    public int getValidRows() { return validRows; }
    public int getInvalidRows() { return invalidRows; }
    public ImportBatchStatus getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCommittedAt() { return committedAt; }

    public void markCommitted(Instant now) {
        this.status = ImportBatchStatus.COMMITTED;
        this.committedAt = now;
    }

    public void markExpired() {
        this.status = ImportBatchStatus.EXPIRED;
    }
}
