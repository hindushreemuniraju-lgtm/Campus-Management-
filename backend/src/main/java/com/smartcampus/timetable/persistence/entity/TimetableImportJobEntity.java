package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportSourceFormat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "timetable_import_jobs")
public class TimetableImportJobEntity {

    @Id
    private UUID id;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "detected_mime_type", nullable = false, length = 100)
    private String detectedMimeType;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_format", nullable = false, length = 20)
    private ImportSourceFormat sourceFormat;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "file_sha256", nullable = false, length = 64)
    private String fileSha256;

    @Column(name = "temp_storage_key", length = 255)
    private String tempStorageKey;

    @Column(name = "page_count", nullable = false)
    private int pageCount = 1;

    @Column(name = "selected_pages", length = 64)
    private String selectedPages;

    @Column(name = "academic_year_id")
    private UUID academicYearId;

    @Column(name = "department_id")
    private UUID departmentId;

    @Column(name = "semester_id")
    private UUID semesterId;

    @Column(name = "section_id")
    private UUID sectionId;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "extracted_institution_name", length = 200)
    private String extractedInstitutionName;

    @Column(name = "extracted_metadata_json", columnDefinition = "TEXT")
    private String extractedMetadataJson;

    @Column(name = "extraction_method", length = 40)
    private String extractionMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_status", nullable = false, length = 30)
    private ImportJobStatus jobStatus;

    @Column(name = "progress_percent", nullable = false)
    private int progressPercent;

    @Column(name = "error_code", length = 60)
    private String errorCode;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "warnings_json", columnDefinition = "TEXT")
    private String warningsJson;

    @Column(name = "timetable_version_id")
    private UUID timetableVersionId;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Version
    private long version;

    protected TimetableImportJobEntity() {
    }

    public TimetableImportJobEntity(
            UUID id,
            String originalFilename,
            String detectedMimeType,
            ImportSourceFormat sourceFormat,
            long fileSizeBytes,
            String fileSha256,
            String tempStorageKey,
            int pageCount,
            String selectedPages,
            UUID academicYearId,
            UUID departmentId,
            UUID semesterId,
            UUID sectionId,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            ImportJobStatus jobStatus,
            String createdBy,
            Instant now,
            Instant expiresAt
    ) {
        this.id = id;
        this.originalFilename = originalFilename;
        this.detectedMimeType = detectedMimeType;
        this.sourceFormat = sourceFormat;
        this.fileSizeBytes = fileSizeBytes;
        this.fileSha256 = fileSha256;
        this.tempStorageKey = tempStorageKey;
        this.pageCount = Math.max(1, pageCount);
        this.selectedPages = selectedPages;
        this.academicYearId = academicYearId;
        this.departmentId = departmentId;
        this.semesterId = semesterId;
        this.sectionId = sectionId;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.jobStatus = jobStatus;
        this.progressPercent = 0;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
        this.expiresAt = expiresAt;
    }

    public UUID getId() { return id; }
    public String getOriginalFilename() { return originalFilename; }
    public String getDetectedMimeType() { return detectedMimeType; }
    public ImportSourceFormat getSourceFormat() { return sourceFormat; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public String getFileSha256() { return fileSha256; }
    public String getTempStorageKey() { return tempStorageKey; }
    public void setTempStorageKey(String tempStorageKey) { this.tempStorageKey = tempStorageKey; }
    public int getPageCount() { return pageCount; }
    public void setPageCount(int pageCount) { this.pageCount = pageCount; }
    public String getSelectedPages() { return selectedPages; }
    public void setSelectedPages(String selectedPages) { this.selectedPages = selectedPages; }
    public UUID getAcademicYearId() { return academicYearId; }
    public void setAcademicYearId(UUID academicYearId) { this.academicYearId = academicYearId; }
    public UUID getDepartmentId() { return departmentId; }
    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }
    public UUID getSemesterId() { return semesterId; }
    public void setSemesterId(UUID semesterId) { this.semesterId = semesterId; }
    public UUID getSectionId() { return sectionId; }
    public void setSectionId(UUID sectionId) { this.sectionId = sectionId; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getExtractedInstitutionName() { return extractedInstitutionName; }
    public void setExtractedInstitutionName(String extractedInstitutionName) { this.extractedInstitutionName = extractedInstitutionName; }
    public String getExtractedMetadataJson() { return extractedMetadataJson; }
    public void setExtractedMetadataJson(String extractedMetadataJson) { this.extractedMetadataJson = extractedMetadataJson; }
    public String getExtractionMethod() { return extractionMethod; }
    public void setExtractionMethod(String extractionMethod) { this.extractionMethod = extractionMethod; }
    public ImportJobStatus getJobStatus() { return jobStatus; }
    public void setJobStatus(ImportJobStatus jobStatus) { this.jobStatus = jobStatus; }
    public int getProgressPercent() { return progressPercent; }
    public void setProgressPercent(int progressPercent) { this.progressPercent = progressPercent; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getWarningsJson() { return warningsJson; }
    public void setWarningsJson(String warningsJson) { this.warningsJson = warningsJson; }
    public UUID getTimetableVersionId() { return timetableVersionId; }
    public void setTimetableVersionId(UUID timetableVersionId) { this.timetableVersionId = timetableVersionId; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getExpiresAt() { return expiresAt; }
}
