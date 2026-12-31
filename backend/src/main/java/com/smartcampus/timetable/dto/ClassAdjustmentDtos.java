package com.smartcampus.timetable.dto;

import com.smartcampus.timetable.domain.AdjustmentApprovalMode;
import com.smartcampus.timetable.domain.AdjustmentStatus;
import com.smartcampus.timetable.domain.AdjustmentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public final class ClassAdjustmentDtos {

    private ClassAdjustmentDtos() {
    }

    public record CreateAdjustmentRequest(
            @NotNull AdjustmentType adjustmentType,
            @NotNull UUID sourceEntryId,
            @NotNull LocalDate sourceDate,
            @NotNull UUID receivingTeacherId,
            UUID targetEntryId,
            LocalDate targetDate,
            UUID proposedPeriodId,
            UUID proposedSubjectId,
            UUID proposedClassroomId,
            Integer spanPeriods,
            @NotBlank String reason
    ) {}

    public record DecisionRequest(String note) {}

    public record UpdateAdjustmentPolicyRequest(
            @NotNull AdjustmentApprovalMode approvalMode,
            boolean allowCrossSectionExchange,
            int expiryHoursBeforeClass
    ) {}

    public record AdjustmentPolicyDto(
            AdjustmentApprovalMode approvalMode,
            boolean allowCrossSectionExchange,
            int expiryHoursBeforeClass,
            String updatedBy,
            Instant updatedAt
    ) {}

    public record ClassAdjustmentDto(
            UUID id,
            AdjustmentType adjustmentType,
            AdjustmentStatus requestStatus,
            AdjustmentApprovalMode approvalMode,
            UUID requestingTeacherId,
            String requestingFacultyId,
            String requestingTeacherName,
            UUID receivingTeacherId,
            String receivingFacultyId,
            String receivingTeacherName,
            UUID sourceEntryId,
            LocalDate sourceDate,
            int sourcePeriodNumber,
            LocalTime sourceStartTime,
            LocalTime sourceEndTime,
            String sourceSubjectCode,
            String sourceSubjectName,
            String departmentCode,
            int semesterNumber,
            String sectionName,
            UUID targetEntryId,
            LocalDate targetDate,
            String targetSubjectCode,
            UUID proposedPeriodId,
            UUID proposedSubjectId,
            String proposedSubjectCode,
            UUID proposedClassroomId,
            int spanPeriods,
            String reason,
            boolean requestingConsented,
            boolean receivingConsented,
            boolean adminApproved,
            boolean adminDirected,
            String decisionNote,
            String conflictReason,
            Instant expiresAt,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record TeacherOptionDto(
            UUID id,
            String facultyId,
            String fullName,
            String departmentCode
    ) {}

    public record AdminAdjustmentDashboardDto(
            long pendingCount,
            long acceptedCount,
            long rejectedCount,
            long conflictedCount,
            AdjustmentPolicyDto policy
    ) {}
}
