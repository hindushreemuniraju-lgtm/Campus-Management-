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
            UUID classroomId,
            String roomCode,
            String roomName,
            ClassType classType,
            String notes
    ) {}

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
            int entryCount
    ) {}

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

    public record UpsertEntryRequest(
            @NotNull DayOfWeek dayOfWeek,
            @NotNull UUID periodId,
            @NotNull UUID subjectId,
            @NotNull UUID facultyAssignmentId,
            @NotNull UUID classroomId,
            @NotNull ClassType classType,
            String notes
    ) {}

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
            long configuredClassrooms,
            long scheduledClasses,
            List<UploadBatchDto> recentUploads
    ) {}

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
            boolean upcomingClass
    ) {}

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
