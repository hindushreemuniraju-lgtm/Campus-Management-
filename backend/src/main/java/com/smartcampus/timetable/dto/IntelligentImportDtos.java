package com.smartcampus.timetable.dto;

import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.domain.TimetableAliasType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class IntelligentImportDtos {

    private IntelligentImportDtos() {
    }

    public record ImportJobSummaryDto(
            UUID id,
            String originalFilename,
            ImportSourceFormat sourceFormat,
            long fileSizeBytes,
            int pageCount,
            String selectedPages,
            String extractionMethod,
            ImportJobStatus jobStatus,
            int progressPercent,
            String extractedInstitutionName,
            UUID academicYearId,
            UUID departmentId,
            UUID semesterId,
            UUID sectionId,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            UUID timetableVersionId,
            String errorCode,
            String errorMessage,
            String createdBy,
            Instant createdAt,
            Instant expiresAt
    ) {}

    public record ImportEntryDto(
            UUID id,
            int rowIndex,
            int pageNumber,
            String rawDayText,
            String rawPeriodText,
            String rawTimeText,
            String rawSubjectText,
            String rawFacultyText,
            String rawRoomText,
            String rawClassTypeText,
            DayOfWeek dayOfWeek,
            UUID periodId,
            LocalTime startTime,
            LocalTime endTime,
            UUID subjectId,
            UUID facultyAssignmentId,
            UUID classroomId,
            ClassType classType,
            boolean breakSlot,
            int spanPeriods,
            ImportMatchStatus matchStatus,
            String confidenceNote,
            List<String> validationErrors,
            boolean resolvedByAdmin
    ) {}

    public record ImportJobDetailDto(
            ImportJobSummaryDto job,
            List<String> warnings,
            List<ImportEntryDto> entries,
            boolean ocrEngineAvailable
    ) {}

    public record UpdateImportContextRequest(
            UUID academicYearId,
            UUID departmentId,
            UUID semesterId,
            UUID sectionId,
            LocalDate effectiveFrom,
            LocalDate effectiveTo
    ) {}

    public record UpdateImportEntryRequest(
            DayOfWeek dayOfWeek,
            UUID periodId,
            UUID subjectId,
            UUID facultyAssignmentId,
            UUID classroomId,
            ClassType classType,
            Boolean breakSlot,
            Integer spanPeriods,
            boolean saveSubjectAlias,
            boolean saveFacultyAlias
    ) {}

    public record TimetableAliasDto(
            UUID id,
            TimetableAliasType aliasType,
            String aliasText,
            String normalizedAlias,
            UUID targetId,
            String targetLabel,
            UUID departmentId,
            boolean active
    ) {}

    public record CreateTimetableAliasRequest(
            @NotNull TimetableAliasType aliasType,
            @NotBlank String aliasText,
            @NotNull UUID targetId,
            @NotBlank String targetLabel,
            UUID departmentId
    ) {}
}
