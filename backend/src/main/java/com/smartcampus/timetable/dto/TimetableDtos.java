package com.smartcampus.timetable.dto;

import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.RoomType;
import com.smartcampus.timetable.domain.TimetableStatus;
import com.smartcampus.timetable.domain.UploadBatchStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class TimetableDtos {

    private TimetableDtos() {}

    // --- Classrooms ---
    public record ClassroomDto(
            UUID id,
            String roomCode,
            String roomName,
            String building,
            RoomType roomType,
            int capacity,
            boolean active
    ) {}

    public record CreateClassroomRequest(
            @NotBlank String roomCode,
            @NotBlank String roomName,
            @NotBlank String building,
            @NotNull RoomType roomType,
            @Min(1) int capacity
    ) {}

    public record UpdateClassroomRequest(
            String roomName,
            String building,
            RoomType roomType,
            Integer capacity,
            Boolean active
    ) {}

    // --- Periods ---
    public record PeriodDto(
            UUID id,
            int periodNumber,
            String label,
            LocalTime startTime,
            LocalTime endTime,
            PeriodType periodType,
            int displayOrder,
            boolean active
    ) {}

    public record CreatePeriodRequest(
            @Min(1) int periodNumber,
            @NotBlank String label,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @NotNull PeriodType periodType,
            @Min(1) int displayOrder
    ) {}

    public record UpdatePeriodRequest(
            String label,
            LocalTime startTime,
            LocalTime endTime,
            PeriodType periodType,
            Integer displayOrder,
            Boolean active
    ) {}

    // --- Timetable Versions & Entries ---
    public record TimetableEntryDto(
            UUID id,
            DayOfWeek dayOfWeek,
            UUID periodId,
            int periodNumber,
            String periodLabel,
            LocalTime startTime,
            LocalTime endTime,
            UUID subjectId,
            String subjectCode,
            String subjectName,
            UUID facultyAssignmentId,
            String facultyId,
            String teacherName,
            List<UUID> additionalFacultyAssignmentIds,
            List<String> coFacultyLabels,
            UUID classroomId,
            String roomCode,
            String roomName,
            ClassType classType,
            String notes,
            boolean facultyExemptConfirmed,
            UUID spanGroupId,
            LocalTime blockStartTime,
            LocalTime blockEndTime
    ) {
        public TimetableEntryDto(
                UUID id,
                DayOfWeek dayOfWeek,
                UUID periodId,
                int periodNumber,
                String periodLabel,
                LocalTime startTime,
                LocalTime endTime,
                UUID subjectId,
                String subjectCode,
                String subjectName,
                UUID facultyAssignmentId,
                String facultyId,
                String teacherName,
                UUID classroomId,
                String roomCode,
                String roomName,
                ClassType classType,
                String notes
        ) {
            this(id, dayOfWeek, periodId, periodNumber, periodLabel, startTime, endTime, subjectId, subjectCode,
                    subjectName, facultyAssignmentId, facultyId, teacherName, List.of(), List.of(), classroomId,
                    roomCode, roomName, classType, notes, false, null, null, null);
        }
    }

    public record TimetableSummaryDto(
            UUID id,
            UUID academicYearId,
            String academicYearLabel,
            UUID departmentId,
            String departmentCode,
            UUID semesterId,
            int semesterNumber,
            UUID sectionId,
            String sectionName,
            int versionNumber,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            TimetableStatus status,
            String createdBy,
            String publishedBy,
            Instant publishedAt,
            int entryCount,
            String archivedBy,
            Instant archivedAt,
            String archiveReason,
            UUID replacesVersionId,
            UUID replacedByVersionId,
            long dependentRecordCount,
            boolean deletable
    ) {
        public TimetableSummaryDto(
                UUID id,
                UUID academicYearId,
                String academicYearLabel,
                UUID departmentId,
                String departmentCode,
                UUID semesterId,
                int semesterNumber,
                UUID sectionId,
                String sectionName,
                int versionNumber,
                LocalDate effectiveFrom,
                LocalDate effectiveTo,
                TimetableStatus status,
                String createdBy,
                String publishedBy,
                Instant publishedAt,
                int entryCount
        ) {
            this(id, academicYearId, academicYearLabel, departmentId, departmentCode, semesterId, semesterNumber,
                    sectionId, sectionName, versionNumber, effectiveFrom, effectiveTo, status, createdBy, publishedBy,
                    publishedAt, entryCount, null, null, null, null, null, 0L, status == TimetableStatus.DRAFT);
        }
    }

    public record TimetableDetailDto(
            TimetableSummaryDto summary,
            List<TimetableEntryDto> entries,
            List<PeriodDto> periods
    ) {}

    public record CreateTimetableRequest(
            @NotNull UUID academicYearId,
            @NotNull UUID departmentId,
            @NotNull UUID semesterId,
            @NotNull UUID sectionId,
            @NotNull LocalDate effectiveFrom,
            @NotNull LocalDate effectiveTo,
            UUID copyFromVersionId
    ) {}

    public record UpdateDraftMetadataRequest(
            @NotNull LocalDate effectiveFrom,
            @NotNull LocalDate effectiveTo
    ) {}

    public record ArchiveTimetableRequest(
            String reason
    ) {}

    public record CreateReplacementDraftRequest(
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            Boolean copyEntries
    ) {}

    public record PublishTimetableRequest(
            Boolean replaceOverlappingPublished,
            String archiveReason
    ) {}

    public record UpsertEntryRequest(
            @NotNull DayOfWeek dayOfWeek,
            @NotNull UUID periodId,
            @NotNull UUID subjectId,
            UUID facultyAssignmentId,
            List<UUID> additionalFacultyAssignmentIds,
            @NotNull UUID classroomId,
            @NotNull ClassType classType,
            String notes,
            Boolean confirmNoFaculty,
            UUID spanGroupId,
            LocalTime blockStartTime,
            LocalTime blockEndTime
    ) {
        public UpsertEntryRequest(
                DayOfWeek dayOfWeek,
                UUID periodId,
                UUID subjectId,
                UUID facultyAssignmentId,
                UUID classroomId,
                ClassType classType,
                String notes
        ) {
            this(dayOfWeek, periodId, subjectId, facultyAssignmentId, List.of(), classroomId, classType, notes,
                    false, null, null, null);
        }
    }

    // --- Conflict & Validation ---
    public record TimetableConflictDto(
            String conflictType,
            DayOfWeek dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            String message,
            UUID conflictingEntryId
    ) {}

    public record TimetableValidationResultDto(
            boolean valid,
            List<TimetableConflictDto> conflicts
    ) {}

    // --- Upload ---
    public record TimetableUploadRowErrorDto(
            int rowNumber,
            String field,
            String message
    ) {}

    public record UploadPreviewRowDto(
            int rowNumber,
            DayOfWeek dayOfWeek,
            int periodNumber,
            String subjectCode,
            String facultyId,
            String classroomCode,
            ClassType classType
    ) {}

    public record TimetableUploadPreviewDto(
            UUID batchId,
            String filename,
            int totalRows,
            int validRows,
            int invalidRows,
            boolean readyToConfirm,
            List<TimetableUploadRowErrorDto> errors,
            List<TimetableConflictDto> conflicts,
            List<UploadPreviewRowDto> previewEntries
    ) {}

    public record ConfirmTimetableUploadRequest(
            @NotNull UUID batchId,
            @NotNull UUID academicYearId,
            @NotNull UUID departmentId,
            @NotNull UUID semesterId,
            @NotNull UUID sectionId,
            @NotNull LocalDate effectiveFrom,
            @NotNull LocalDate effectiveTo
    ) {}

    public record UploadBatchDto(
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
    ) {}

    public record TimetableOverviewDto(
            long publishedTimetables,
            long draftTimetables,
            long archivedTimetables,
            long configuredClassrooms,
            long scheduledClasses,
            List<UploadBatchDto> recentUploads
    ) {
        public TimetableOverviewDto(
                long publishedTimetables,
                long draftTimetables,
                long configuredClassrooms,
                long scheduledClasses,
                List<UploadBatchDto> recentUploads
        ) {
            this(publishedTimetables, draftTimetables, 0L, configuredClassrooms, scheduledClasses, recentUploads);
        }
    }

    // --- Teacher & Student Portal Schedules ---
    public record ScheduleSlotDto(
            UUID timetableEntryId,
            UUID timetableVersionId,
            UUID facultyAssignmentId,
            DayOfWeek dayOfWeek,
            int periodNumber,
            String periodLabel,
            PeriodType periodType,
            LocalTime startTime,
            LocalTime endTime,
            String subjectCode,
            String subjectName,
            ClassType classType,
            String classroomCode,
            String classroomName,
            String building,
            String lecturerName,
            String facultyId,
            String departmentCode,
            int semesterNumber,
            String sectionName,
            boolean currentClass,
            boolean upcomingClass,
            boolean adjusted,
            String adjustmentType,
            String originalLecturerName,
            String originalSubjectCode,
            LocalDate overrideDate,
            List<String> coFacultyLabels,
            LocalTime blockStartTime,
            LocalTime blockEndTime
    ) {
        public ScheduleSlotDto(
                UUID timetableEntryId,
                UUID timetableVersionId,
                UUID facultyAssignmentId,
                DayOfWeek dayOfWeek,
                int periodNumber,
                String periodLabel,
                PeriodType periodType,
                LocalTime startTime,
                LocalTime endTime,
                String subjectCode,
                String subjectName,
                ClassType classType,
                String classroomCode,
                String classroomName,
                String building,
                String lecturerName,
                String facultyId,
                String departmentCode,
                int semesterNumber,
                String sectionName,
                boolean currentClass,
                boolean upcomingClass,
                boolean adjusted,
                String adjustmentType,
                String originalLecturerName,
                String originalSubjectCode,
                LocalDate overrideDate
        ) {
            this(timetableEntryId, timetableVersionId, facultyAssignmentId, dayOfWeek, periodNumber, periodLabel,
                    periodType, startTime, endTime, subjectCode, subjectName, classType, classroomCode, classroomName,
                    building, lecturerName, facultyId, departmentCode, semesterNumber, sectionName, currentClass,
                    upcomingClass, adjusted, adjustmentType, originalLecturerName, originalSubjectCode, overrideDate,
                    List.of(), null, null);
        }

        public ScheduleSlotDto(
                UUID timetableEntryId,
                UUID timetableVersionId,
                UUID facultyAssignmentId,
                DayOfWeek dayOfWeek,
                int periodNumber,
                String periodLabel,
                PeriodType periodType,
                LocalTime startTime,
                LocalTime endTime,
                String subjectCode,
                String subjectName,
                ClassType classType,
                String classroomCode,
                String classroomName,
                String building,
                String lecturerName,
                String facultyId,
                String departmentCode,
                int semesterNumber,
                String sectionName,
                boolean currentClass,
                boolean upcomingClass
        ) {
            this(timetableEntryId, timetableVersionId, facultyAssignmentId, dayOfWeek, periodNumber, periodLabel,
                    periodType, startTime, endTime, subjectCode, subjectName, classType, classroomCode, classroomName,
                    building, lecturerName, facultyId, departmentCode, semesterNumber, sectionName, currentClass,
                    upcomingClass, false, null, null, null, null, List.of(), null, null);
        }
    }

    public record TeacherTimetableResponse(
            LocalDate weekStart,
            LocalDate weekEnd,
            LocalDate today,
            double totalWeeklyHours,
            ScheduleSlotDto currentClass,
            ScheduleSlotDto nextClass,
            List<ScheduleSlotDto> slots,
            List<PeriodDto> periods
    ) {}

    public record StudentTimetableResponse(
            boolean published,
            String departmentCode,
            String academicYearLabel,
            int semesterNumber,
            String sectionName,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            LocalDate weekStart,
            LocalDate weekEnd,
            LocalDate today,
            ScheduleSlotDto currentClass,
            ScheduleSlotDto nextClass,
            List<ScheduleSlotDto> slots,
            List<PeriodDto> periods
    ) {}
}
