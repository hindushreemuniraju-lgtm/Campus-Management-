package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.timetable.domain.TimetableStatus;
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
import java.time.LocalDate;
import java.util.UUID;

/**
 * JPA entity mapped to {@code timetable_versions}.
 * Preserves draft, published, and archived schedules per section and academic term.
 */
@Entity
@Table(name = "timetable_versions")
public class TimetableVersionEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false)
    private AcademicYearEntity academicYear;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_id", nullable = false)
    private SemesterEntity semester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private DepartmentEntity department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private SectionEntity section;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to", nullable = false)
    private LocalDate effectiveTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TimetableStatus status;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "published_by", length = 64)
    private String publishedBy;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "archived_by", length = 64)
    private String archivedBy;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "archive_reason", length = 255)
    private String archiveReason;

    @Column(name = "replaces_version_id")
    private UUID replacesVersionId;

    @Column(name = "replaced_by_version_id")
    private UUID replacedByVersionId;

    protected TimetableVersionEntity() {
    }

    public TimetableVersionEntity(
            UUID id,
            AcademicYearEntity academicYear,
            SemesterEntity semester,
            DepartmentEntity department,
            SectionEntity section,
            int versionNumber,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            TimetableStatus status,
            String createdBy
    ) {
        this.id = id;
        this.academicYear = academicYear;
        this.semester = semester;
        this.department = department;
        this.section = section;
        this.versionNumber = versionNumber;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.status = status;
        this.createdBy = createdBy;
    }

    public UUID getId() { return id; }
    public AcademicYearEntity getAcademicYear() { return academicYear; }
    public SemesterEntity getSemester() { return semester; }
    public DepartmentEntity getDepartment() { return department; }
    public SectionEntity getSection() { return section; }
    public int getVersionNumber() { return versionNumber; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public TimetableStatus getStatus() { return status; }
    public String getCreatedBy() { return createdBy; }
    public String getPublishedBy() { return publishedBy; }
    public Instant getPublishedAt() { return publishedAt; }
    public String getArchivedBy() { return archivedBy; }
    public Instant getArchivedAt() { return archivedAt; }
    public String getArchiveReason() { return archiveReason; }
    public UUID getReplacesVersionId() { return replacesVersionId; }
    public UUID getReplacedByVersionId() { return replacedByVersionId; }

    public void updateEffectiveDates(LocalDate effectiveFrom, LocalDate effectiveTo) {
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
    }

    public void markReplaces(UUID replacesVersionId) {
        this.replacesVersionId = replacesVersionId;
    }

    public void publish(String adminIdentifier, Instant now) {
        this.status = TimetableStatus.PUBLISHED;
        this.publishedBy = adminIdentifier;
        this.publishedAt = now;
    }

    public void archive() {
        this.status = TimetableStatus.ARCHIVED;
    }

    public void archive(String adminIdentifier, Instant now, String reason, UUID replacedByVersionId) {
        this.status = TimetableStatus.ARCHIVED;
        this.archivedBy = adminIdentifier;
        this.archivedAt = now;
        this.archiveReason = reason != null && !reason.isBlank() ? reason.trim() : null;
        if (replacedByVersionId != null) {
            this.replacedByVersionId = replacedByVersionId;
        }
    }
}
