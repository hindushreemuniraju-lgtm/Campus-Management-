package com.smartcampus.attendance.dto;

import com.smartcampus.attendance.domain.CorrectionOrigin;
import com.smartcampus.attendance.domain.CorrectionRequestStatus;
import com.smartcampus.common.domain.AttendanceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public final class AttendanceCorrectionDtos {

    private AttendanceCorrectionDtos() {}

    public record CreateCorrectionRequestDto(
            @NotNull UUID attendanceRecordId,
            @NotBlank(message = "Explanation is required")
            @Size(max = 500, message = "Explanation must not exceed 500 characters")
            String explanation
    ) {}

    public record CorrectionDecisionDto(
            @NotBlank(message = "Decision reason is required")
            @Size(max = 500, message = "Reason must not exceed 500 characters")
            String reason
    ) {}

    public record CorrectionRequestViewDto(
            UUID id,
            UUID attendanceRecordId,
            UUID sessionId,
            UUID studentId,
            String studentName,
            String usn,
            String subjectCode,
            String subjectName,
            String departmentCode,
            int semesterNumber,
            String sectionName,
            LocalDate classDate,
            LocalTime startTime,
            LocalTime endTime,
            String lecturerName,
            String facultyId,
            AttendanceStatus originalStatus,
            AttendanceStatus currentStatus,
            AttendanceStatus requestedStatus,
            String studentExplanation,
            CorrectionRequestStatus requestStatus,
            Instant originalSubmittedAt,
            Instant correctionDeadlineAt,
            Instant serverNow,
            boolean locked,
            Instant createdAt,
            Instant reviewedAt,
            String decisionReason,
            Instant expiredAt
    ) {}

    public record CorrectionAuditViewDto(
            UUID id,
            UUID attendanceRecordId,
            UUID attendanceSessionId,
            UUID correctionRequestId,
            String studentName,
            String usn,
            String subjectCode,
            String subjectName,
            String departmentCode,
            String sectionName,
            LocalDate classDate,
            String lecturerName,
            String facultyId,
            AttendanceStatus previousStatus,
            AttendanceStatus newStatus,
            Instant originalSubmittedAt,
            Instant correctionDeadlineAt,
            Instant correctedAt,
            String correctionReason,
            CorrectionOrigin correctionOrigin,
            String correlationId
    ) {}

    public record AdminCorrectionOverviewDto(
            long totalRequests,
            long pendingRequests,
            long approvedRequests,
            long rejectedRequests,
            long expiredRequests,
            long directCorrections
    ) {}
}
