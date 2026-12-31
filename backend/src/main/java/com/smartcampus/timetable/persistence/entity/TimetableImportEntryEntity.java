package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "timetable_import_entries")
public class TimetableImportEntryEntity {

    @Id
    private UUID id;

    @Column(name = "import_job_id", nullable = false)
    private UUID importJobId;

    @Column(name = "row_index", nullable = false)
    private int rowIndex;

    @Column(name = "page_number", nullable = false)
    private int pageNumber = 1;

    @Column(name = "raw_day_text", length = 60)
    private String rawDayText;

    @Column(name = "raw_period_text", length = 60)
    private String rawPeriodText;

    @Column(name = "raw_time_text", length = 80)
    private String rawTimeText;

    @Column(name = "raw_subject_text", length = 160)
    private String rawSubjectText;

    @Column(name = "raw_faculty_text", length = 160)
    private String rawFacultyText;

    @Column(name = "raw_room_text", length = 100)
    private String rawRoomText;

    @Column(name = "raw_class_type_text", length = 60)
    private String rawClassTypeText;

    @Column(name = "raw_batch_text", length = 60)
    private String rawBatchText;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", length = 15)
    private DayOfWeek dayOfWeek;

    @Column(name = "period_id")
    private UUID periodId;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Column(name = "subject_id")
    private UUID subjectId;

    @Column(name = "faculty_assignment_id")
    private UUID facultyAssignmentId;

    @Column(name = "classroom_id")
    private UUID classroomId;

    @Enumerated(EnumType.STRING)
    @Column(name = "class_type", length = 20)
    private ClassType classType;

    @Column(name = "is_break", nullable = false)
    private boolean breakSlot;

    @Column(name = "span_periods", nullable = false)
    private int spanPeriods = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 30)
    private ImportMatchStatus matchStatus;

    @Column(name = "confidence_note", length = 255)
    private String confidenceNote;

    @Column(name = "validation_errors_json", columnDefinition = "TEXT")
    private String validationErrorsJson;

    @Column(name = "resolved_by_admin", nullable = false)
    private boolean resolvedByAdmin;

    @Column(name = "additional_faculty_assignment_ids_json", columnDefinition = "TEXT")
    private String additionalFacultyAssignmentIdsJson;

    @Column(name = "faculty_exempt_confirmed", nullable = false)
    private boolean facultyExemptConfirmed;

    @Column(name = "faculty_exempt_confirmed_by", length = 64)
    private String facultyExemptConfirmedBy;

    @Column(name = "period_timing_confirmed", nullable = false)
    private boolean periodTimingConfirmed;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TimetableImportEntryEntity() {
    }

    public TimetableImportEntryEntity(
            UUID id,
            UUID importJobId,
            int rowIndex,
            int pageNumber,
            ImportMatchStatus matchStatus,
            Instant now
    ) {
        this.id = id;
        this.importJobId = importJobId;
        this.rowIndex = rowIndex;
        this.pageNumber = Math.max(1, pageNumber);
        this.matchStatus = matchStatus;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getImportJobId() { return importJobId; }
    public int getRowIndex() { return rowIndex; }
    public void setRowIndex(int rowIndex) { this.rowIndex = rowIndex; }
    public int getPageNumber() { return pageNumber; }
    public String getRawDayText() { return rawDayText; }
    public void setRawDayText(String rawDayText) { this.rawDayText = rawDayText; }
    public String getRawPeriodText() { return rawPeriodText; }
    public void setRawPeriodText(String rawPeriodText) { this.rawPeriodText = rawPeriodText; }
    public String getRawTimeText() { return rawTimeText; }
    public void setRawTimeText(String rawTimeText) { this.rawTimeText = rawTimeText; }
    public String getRawSubjectText() { return rawSubjectText; }
    public void setRawSubjectText(String rawSubjectText) { this.rawSubjectText = rawSubjectText; }
    public String getRawFacultyText() { return rawFacultyText; }
    public void setRawFacultyText(String rawFacultyText) { this.rawFacultyText = rawFacultyText; }
    public String getRawRoomText() { return rawRoomText; }
    public void setRawRoomText(String rawRoomText) { this.rawRoomText = rawRoomText; }
    public String getRawClassTypeText() { return rawClassTypeText; }
    public void setRawClassTypeText(String rawClassTypeText) { this.rawClassTypeText = rawClassTypeText; }
    public String getRawBatchText() { return rawBatchText; }
    public void setRawBatchText(String rawBatchText) { this.rawBatchText = rawBatchText; }
    public DayOfWeek getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(DayOfWeek dayOfWeek) { this.dayOfWeek = dayOfWeek; }
    public UUID getPeriodId() { return periodId; }
    public void setPeriodId(UUID periodId) { this.periodId = periodId; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public UUID getSubjectId() { return subjectId; }
    public void setSubjectId(UUID subjectId) { this.subjectId = subjectId; }
    public UUID getFacultyAssignmentId() { return facultyAssignmentId; }
    public void setFacultyAssignmentId(UUID facultyAssignmentId) { this.facultyAssignmentId = facultyAssignmentId; }
    public UUID getClassroomId() { return classroomId; }
    public void setClassroomId(UUID classroomId) { this.classroomId = classroomId; }
    public ClassType getClassType() { return classType; }
    public void setClassType(ClassType classType) { this.classType = classType; }
    public boolean isBreakSlot() { return breakSlot; }
    public void setBreakSlot(boolean breakSlot) { this.breakSlot = breakSlot; }
    public int getSpanPeriods() { return spanPeriods; }
    public void setSpanPeriods(int spanPeriods) { this.spanPeriods = Math.max(1, spanPeriods); }
    public ImportMatchStatus getMatchStatus() { return matchStatus; }
    public void setMatchStatus(ImportMatchStatus matchStatus) { this.matchStatus = matchStatus; }
    public String getConfidenceNote() { return confidenceNote; }
    public void setConfidenceNote(String confidenceNote) { this.confidenceNote = confidenceNote; }
    public String getValidationErrorsJson() { return validationErrorsJson; }
    public void setValidationErrorsJson(String validationErrorsJson) { this.validationErrorsJson = validationErrorsJson; }
    public boolean isResolvedByAdmin() { return resolvedByAdmin; }
    public void setResolvedByAdmin(boolean resolvedByAdmin) { this.resolvedByAdmin = resolvedByAdmin; }
    public String getAdditionalFacultyAssignmentIdsJson() { return additionalFacultyAssignmentIdsJson; }
    public void setAdditionalFacultyAssignmentIdsJson(String json) { this.additionalFacultyAssignmentIdsJson = json; }
    public boolean isFacultyExemptConfirmed() { return facultyExemptConfirmed; }
    public void setFacultyExemptConfirmed(boolean confirmed) { this.facultyExemptConfirmed = confirmed; }
    public String getFacultyExemptConfirmedBy() { return facultyExemptConfirmedBy; }
    public void setFacultyExemptConfirmedBy(String confirmedBy) { this.facultyExemptConfirmedBy = confirmedBy; }
    public boolean isPeriodTimingConfirmed() { return periodTimingConfirmed; }
    public void setPeriodTimingConfirmed(boolean confirmed) { this.periodTimingConfirmed = confirmed; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
