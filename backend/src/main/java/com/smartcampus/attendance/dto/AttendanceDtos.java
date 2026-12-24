package com.smartcampus.attendance.dto;

import com.smartcampus.attendance.domain.AttendanceSessionStatus;
import com.smartcampus.common.domain.AttendanceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class AttendanceDtos {

    private AttendanceDtos() {}

    public record EligibleClassDto(
            UUID timetableEntryId,
            UUID timetableVersionId,
            LocalDate classDate,
            DayOfWeek dayOfWeek,
            int periodNumber,
            String periodLabel,
            LocalTime startTime,
            LocalTime endTime,
            String departmentCode,
            int semesterNumber,
            String sectionName,
            String subjectCode,
            String subjectName,
            String classroomCode,
            int enrolledStudentCount,
            UUID existingSessionId,
            AttendanceSessionStatus existingStatus
    ) {}

    public record CreateSessionRequest(
            @NotNull UUID timetableEntryId,
            @NotNull LocalDate classDate
    ) {}

    public record StudentAttendanceMarkDto(
            @NotNull UUID studentId,
            @NotNull AttendanceStatus status
    ) {}

    public record UpdateDraftRequest(
            @NotNull Long version,
            @NotEmpty @Valid List<StudentAttendanceMarkDto> marks
    ) {}

    public record SubmitAttendanceRequest(
            @NotNull Long version,
            @NotEmpty @Valid List<StudentAttendanceMarkDto> marks
    ) {}

    public record AttendanceRosterStudentDto(
            UUID recordId,
            UUID studentId,
            String usn,
            String studentName,
            AttendanceStatus originalStatus,
            AttendanceStatus currentStatus,
            Instant originalMarkedAt
    ) {}

    public record AttendanceSessionSummaryDto(
            UUID id,
            UUID timetableEntryId,
            LocalDate classDate,
            String academicYearLabel,
            String departmentCode,
            int semesterNumber,
            String sectionName,
            String subjectCode,
            String subjectName,
            String lecturerName,
            String facultyId,
            LocalTime startTime,
            LocalTime endTime,
            AttendanceSessionStatus sessionStatus,
            Instant originalSubmittedAt,
            Instant correctionDeadlineAt,
            String submittedBy,
            long version,
            int totalStudents,
            long presentCount,
            long absentCount,
            long unmarkedCount
    ) {}

    public record AttendanceSessionDetailDto(
            AttendanceSessionSummaryDto session,
            List<AttendanceRosterStudentDto> roster
    ) {}

    // --- Student Attendance Portal ---
    public record SubjectAttendanceDto(
            UUID subjectId,
            String subjectCode,
            String subjectName,
            long totalSessions,
            long presentSessions,
            long absentSessions,
            BigDecimal percentage,
            boolean belowThreshold,
            String policyBand,
            String statusLabel,
            Long additionalClassesNeeded,
            Long skippableClasses
    ) {}

    public record StudentAttendanceRecordDto(
            UUID recordId,
            UUID sessionId,
            LocalDate classDate,
            LocalTime startTime,
            LocalTime endTime,
            String subjectCode,
            String subjectName,
            String lecturerName,
            String departmentCode,
            int semesterNumber,
            String sectionName,
            AttendanceStatus status,
            Instant originalSubmittedAt
    ) {}

    public record StudentAttendanceSummaryDto(
            boolean hasAttendance,
            long totalConductedSessions,
            long totalPresent,
            long totalAbsent,
            BigDecimal overallPercentage,
            BigDecimal minimumThresholdPercentage,
            boolean belowThreshold,
            boolean hasSubjectShortage,
            long shortageSubjectsCount,
            String policyBand,
            String statusLabel,
            Long additionalClassesNeeded,
            Long skippableClasses,
            List<SubjectAttendanceDto> subjects,
            List<StudentAttendanceRecordDto> recentRecords
    ) {}

    // --- Admin Attendance Oversight ---
    public record DepartmentAttendanceSummaryDto(
            String departmentCode,
            long totalRecords,
            long presentRecords,
            BigDecimal percentage
    ) {}

    public record AdminAttendanceOverviewDto(
            long submittedSessions,
            long draftSessions,
            long totalSubmittedStudentMarks,
            long lowAttendanceStudentsCount,
            BigDecimal minimumThresholdPercentage,
            List<DepartmentAttendanceSummaryDto> byDepartment
    ) {}

    public record AdminStudentAttendanceReportRowDto(
            UUID studentId,
            String usn,
            String studentName,
            long totalSessions,
            long presentSessions,
            long absentSessions,
            BigDecimal percentage,
            boolean belowThreshold,
            boolean hasSubjectShortage,
            long shortageSubjectsCount,
            String policyBand,
            String statusLabel
    ) {}
}
