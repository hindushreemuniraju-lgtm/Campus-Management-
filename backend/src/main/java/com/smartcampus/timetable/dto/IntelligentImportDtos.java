package com.smartcampus.timetable.dto;

import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.domain.TimetableAliasType;
import jakarta.validation.Valid;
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
            List<UUID> additionalFacultyAssignmentIds,
            List<String> facultyTokens,
            UUID classroomId,
            ClassType classType,
            boolean breakSlot,
            int spanPeriods,
            boolean facultyExemptConfirmed,
            String facultyExemptConfirmedBy,
            boolean periodTimingConfirmed,
            ImportMatchStatus matchStatus,
            String confidenceNote,
            List<String> validationErrors,
            boolean resolvedByAdmin
    ) {}

    public record UnresolvedItemDto(
            String category,
            String rawValue,
            String secondaryHint,
            LocalTime startTimeHint,
            LocalTime endTimeHint,
            int occurrenceCount,
            List<UUID> affectedEntryIds
    ) {}

    public record PeriodTimingMismatchDto(
            UUID periodId,
            int periodNumber,
            String periodLabel,
            LocalTime configuredStartTime,
            LocalTime configuredEndTime,
            LocalTime extractedStartTime,
            LocalTime extractedEndTime,
            int occurrenceCount,
            List<UUID> affectedEntryIds
    ) {}

    public record MatchedTeacherCandidateDto(
            UUID teacherId,
            String facultyId,
            String fullName,
            String departmentCode,
            String matchType,
            boolean alreadyAssignedToSubject
    ) {}

    public record MissingAssignmentSuggestionDto(
            String facultyToken,
            UUID matchedTeacherId,
            String matchedFacultyId,
            String matchedTeacherName,
            String matchType,
            UUID subjectId,
            String subjectCode,
            String subjectName,
            int occurrenceCount,
            List<UUID> affectedEntryIds,
            List<MatchedTeacherCandidateDto> candidates,
            boolean readyToCreate
    ) {}

    public record SubjectTimingIssueDto(
            UUID subjectId,
            String subjectCode,
            String currentName
    ) {}

    public record ActivityWithoutFacultyDto(
            ClassType classType,
            String subjectLabel,
            UUID subjectId,
            boolean allowWithoutFaculty,
            boolean requiresAdminConfirmation,
            String policyDescription,
            int occurrenceCount,
            List<UUID> affectedEntryIds
    ) {}

    public record CreateMissingAssignmentItem(
            @NotNull UUID teacherId,
            @NotNull UUID subjectId,
            String facultyToken,
            boolean saveAlias
    ) {}

    public record CreateMissingAssignmentsRequest(
            @NotNull @Valid List<CreateMissingAssignmentItem> items
    ) {}

    public record ImportResolutionSummaryDto(
            int resolvedCount,
            int uncertainCount,
            int missingCount,
            int conflictCount,
            int breakCount,
            List<UnresolvedItemDto> missingSubjects,
            List<UnresolvedItemDto> missingFaculty,
            List<UnresolvedItemDto> missingClassrooms,
            List<UnresolvedItemDto> missingPeriods,
            List<PeriodTimingMismatchDto> periodTimingMismatches,
            List<MissingAssignmentSuggestionDto> missingAssignments,
            List<SubjectTimingIssueDto> subjectTimingIssues,
            List<ActivityWithoutFacultyDto> activitiesWithoutFaculty
    ) {
        public ImportResolutionSummaryDto(
                int resolvedCount,
                int uncertainCount,
                int missingCount,
                int conflictCount,
                int breakCount,
                List<UnresolvedItemDto> missingSubjects,
                List<UnresolvedItemDto> missingFaculty,
                List<UnresolvedItemDto> missingClassrooms,
                List<UnresolvedItemDto> missingPeriods,
                List<PeriodTimingMismatchDto> periodTimingMismatches
        ) {
            this(resolvedCount, uncertainCount, missingCount, conflictCount, breakCount,
                    missingSubjects, missingFaculty, missingClassrooms, missingPeriods,
                    periodTimingMismatches, List.of(), List.of(), List.of());
        }

        public ImportResolutionSummaryDto(
                int resolvedCount,
                int uncertainCount,
                int missingCount,
                int conflictCount,
                int breakCount,
                List<UnresolvedItemDto> missingSubjects,
                List<UnresolvedItemDto> missingFaculty,
                List<UnresolvedItemDto> missingClassrooms,
                List<UnresolvedItemDto> missingPeriods,
                List<PeriodTimingMismatchDto> periodTimingMismatches,
                List<MissingAssignmentSuggestionDto> missingAssignments,
                List<SubjectTimingIssueDto> subjectTimingIssues
        ) {
            this(resolvedCount, uncertainCount, missingCount, conflictCount, breakCount,
                    missingSubjects, missingFaculty, missingClassrooms, missingPeriods,
                    periodTimingMismatches, missingAssignments, subjectTimingIssues, List.of());
        }
    }

    public record ImportJobDetailDto(
            ImportJobSummaryDto job,
            List<String> warnings,
            List<ImportEntryDto> entries,
            boolean ocrEngineAvailable,
            ImportResolutionSummaryDto resolutionSummary
    ) {}

    public record BulkResolveRequest(
            @NotBlank String category,
            @NotBlank String rawValue,
            UUID targetId,
            UUID secondaryTargetId,
            boolean saveAlias,
            Boolean confirmNoFaculty
    ) {
        public BulkResolveRequest(String category, String rawValue, UUID targetId, UUID secondaryTargetId, boolean saveAlias) {
            this(category, rawValue, targetId, secondaryTargetId, saveAlias, false);
        }
    }

    public record PeriodMismatchResolutionRequest(
            @NotNull UUID periodId,
            @NotBlank String action,
            LocalTime newStartTime,
            LocalTime newEndTime,
            UUID targetPeriodId,
            List<UUID> affectedEntryIds
    ) {}

    public record BulkResolveAllRequest(
            @Valid List<BulkResolveRequest> resolutions,
            @Valid List<PeriodMismatchResolutionRequest> periodResolutions,
            List<UUID> confirmNoFacultyEntryIds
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
            List<UUID> additionalFacultyAssignmentIds,
            UUID classroomId,
            ClassType classType,
            Boolean breakSlot,
            Integer spanPeriods,
            Boolean confirmNoFaculty,
            Boolean confirmPeriodTiming,
            boolean saveSubjectAlias,
            boolean saveFacultyAlias
    ) {
        public UpdateImportEntryRequest(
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
        ) {
            this(dayOfWeek, periodId, subjectId, facultyAssignmentId, List.of(), classroomId, classType,
                    breakSlot, spanPeriods, false, false, saveSubjectAlias, saveFacultyAlias);
        }
    }

    public record ActivityPolicyDto(
            ClassType classType,
            boolean allowWithoutFaculty,
            boolean requiresAdminConfirmation,
            String description,
            String updatedBy,
            Instant updatedAt
    ) {}

    public record UpdateActivityPolicyRequest(
            boolean allowWithoutFaculty,
            Boolean requiresAdminConfirmation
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

    public record AutoSubjectActionDto(
            String action, // CREATE | UPDATE_NAME | LINK_EXISTING
            UUID existingSubjectId,
            String subjectCode,
            String subjectName,
            String previousName,
            com.smartcampus.common.domain.SubjectType subjectType,
            short credits,
            List<String> sourceAliases,
            String source, // LEGEND | EXISTING_DB | ACTIVITY_TEMPLATE
            boolean needsConfirmation,
            String note
    ) {}

    public record AutoPeriodActionDto(
            String action, // CREATE | UPDATE_TIMING | REUSE
            UUID existingPeriodId,
            int periodNumber,
            String label,
            com.smartcampus.timetable.domain.PeriodType periodType,
            LocalTime currentStartTime,
            LocalTime currentEndTime,
            LocalTime proposedStartTime,
            LocalTime proposedEndTime,
            int displayOrder,
            long dependentTimetableEntries,
            boolean needsConfirmation,
            String note
    ) {}

    public record AutoClassroomActionDto(
            String action, // CREATE | REUSE
            UUID existingClassroomId,
            String roomCode,
            String roomName,
            String building,
            com.smartcampus.timetable.domain.RoomType roomType,
            int capacity,
            String note
    ) {}

    public record AutoAssignmentActionDto(
            String action, // CREATE | REUSE | UNRESOLVED
            String subjectCode,
            UUID subjectId,
            String subjectName,
            UUID teacherId,
            String facultyId,
            String teacherName,
            String sourceToken,
            String matchType, // EXACT_ID | ALIAS | EXACT_NAME | UNIQUE_INITIALS | UNIQUE_INITIAL_ORDER | LEGEND | AMBIGUOUS | NOT_FOUND
            boolean saveAlias,
            boolean jointFaculty,
            int occurrenceCount,
            boolean needsConfirmation,
            String note
    ) {}

    public record AutoActivityActionDto(
            ClassType classType,
            String rawLabel,
            String proposedSubjectCode,
            String proposedSubjectName,
            UUID existingSubjectId,
            boolean allowWithoutFaculty,
            boolean confirmWithoutFaculty,
            boolean hasLegendFaculty,
            List<String> matchedFacultyLabels,
            int occurrenceCount,
            List<UUID> affectedEntryIds,
            String note
    ) {}

    public record AutoEntryCorrectionDto(
            UUID entryId,
            int rowIndex,
            DayOfWeek dayOfWeek,
            String rawPeriodText,
            String newPeriodLabel,
            String rawTimeText,
            LocalTime currentStartTime,
            LocalTime currentEndTime,
            LocalTime newStartTime,
            LocalTime newEndTime,
            String rawSubjectText,
            String resolvedSubjectCode,
            String rawFacultyText,
            List<String> resolvedFacultyLabels,
            ClassType classType,
            int spanPeriods,
            String reason
    ) {}

    public record AutoReplacedEntryDiffDto(
            UUID entryId,
            int rowIndex,
            DayOfWeek dayOfWeek,
            String oldPeriod,
            String oldTime,
            String oldSubject,
            String oldStatus,
            boolean wasResolvedByAdmin,
            String newPeriod,
            String newTime,
            String newSubject,
            String newFaculty,
            String action, // REPLACE_STALE | PRESERVE_VALID | REFRESH
            String reason
    ) {}

    public record TimetableFacultyStatusDto(
            String rawName,
            List<String> sourceTokens,
            String source, // GRID | LEGEND | GRID_AND_LEGEND
            List<String> subjectCodes,
            int occurrenceCount,
            String status, // REGISTERED | MISSING | AMBIGUOUS
            String matchType,
            UUID matchedTeacherId,
            String matchedFacultyId,
            String matchedFullName,
            String accountStatus,
            List<MatchedTeacherCandidateDto> candidateOptions,
            List<String> missingSubjectAssignments,
            boolean jointFaculty,
            String suggestedFirstName,
            String suggestedLastName,
            String suggestedDepartmentCode
    ) {}

    public record TimetableFacultyContextDto(
            UUID jobId,
            String originalFilename,
            ImportJobStatus jobStatus,
            UUID academicYearId,
            String academicYearLabel,
            UUID departmentId,
            String departmentCode,
            String departmentName,
            UUID semesterId,
            Integer semesterNumber,
            UUID sectionId,
            String sectionName,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            boolean sourceDocumentRead,
            boolean legendDetected,
            int totalUniqueFaculty,
            int registeredCount,
            int missingCount,
            int ambiguousCount,
            List<TimetableFacultyStatusDto> faculty
    ) {}

    public record AutoAssignFacultyResultDto(
            int assignmentsCreated,
            int assignmentsReused,
            int aliasesCreated,
            List<TimetableFacultyStatusDto> ambiguousFaculty,
            List<TimetableFacultyStatusDto> missingFaculty,
            List<String> missingSubjectCodes,
            ImportJobDetailDto jobDetail
    ) {}

    public record AutoResolveBlockerDto(
            String category, // SUBJECT | FACULTY | PERIOD | ACTIVITY | TIMEZONE | CONFLICT
            String label,
            String reason,
            List<UUID> affectedEntryIds
    ) {}

    public record AutoResolvePreviewDto(
            UUID jobId,
            boolean sourceDocumentRead,
            boolean legendDetected,
            int legendEntryCount,
            int headerPeriodCount,
            String defaultRoom,
            String campusTimezone,
            List<String> counsellors,
            List<AutoSubjectActionDto> subjects,
            List<AutoPeriodActionDto> periods,
            List<AutoClassroomActionDto> classrooms,
            List<AutoAssignmentActionDto> assignments,
            List<AutoActivityActionDto> activities,
            List<AutoEntryCorrectionDto> entryCorrections,
            List<AutoResolveBlockerDto> blockers,
            int totalEntries,
            int readyEntryCount,
            int remainingBlockerCount,
            boolean canPublishAfterApply,
            boolean freshAnalysisUsed,
            boolean structuralCorruptionDetected,
            int staleAdminEntriesToReplace,
            int validAdminEntriesPreserved,
            List<AutoReplacedEntryDiffDto> replacedEntryDiffs,
            List<TimetableFacultyStatusDto> faculty,
            int existingFacultyCount,
            int missingFacultyCount,
            int ambiguousFacultyCount
    ) {}

    public record AutoResolveApplyRequest(
            boolean applySubjectFixes,
            boolean applyMissingSubjects,
            boolean applyPeriods,
            boolean applyPeriodUpdates,
            boolean applyClassrooms,
            boolean applyAssignments,
            boolean applyEntryCorrections,
            boolean confirmPermittedActivitiesWithoutFaculty,
            boolean confirmActivitySubjects,
            boolean confirmInitialOrderMatches,
            boolean updateStaleAliasLabels,
            List<UUID> approvedEntryIdsWithConfirmedNoFaculty,
            Boolean freshAnalysis,
            Boolean replaceStaleAdminEntries
    ) {
        public boolean shouldRunFreshAnalysis() {
            return Boolean.TRUE.equals(freshAnalysis);
        }

        public boolean shouldReplaceStaleAdminEntries() {
            return Boolean.TRUE.equals(replaceStaleAdminEntries);
        }

        public static AutoResolveApplyRequest defaults() {
            return new AutoResolveApplyRequest(
                    true, true, true, true, true, true, true, true, true, true, true, List.of(), false, false);
        }
    }

    public record AutoResolveApplyResultDto(
            int subjectsCreated,
            int subjectsUpdated,
            int periodsCreated,
            int periodsUpdated,
            int classroomsCreated,
            int assignmentsCreated,
            int assignmentsReused,
            int aliasesCreated,
            int aliasesUpdated,
            int entriesCorrected,
            int activitiesConfirmedWithoutFaculty,
            List<AutoResolveBlockerDto> remainingBlockers,
            ImportJobDetailDto jobDetail
    ) {}
}
