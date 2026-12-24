package com.smartcampus.attendance.controller;

import com.smartcampus.attendance.domain.AttendanceSessionStatus;
import com.smartcampus.attendance.dto.AttendanceDtos.AdminAttendanceOverviewDto;
import com.smartcampus.attendance.dto.AttendanceDtos.AdminStudentAttendanceReportRowDto;
import com.smartcampus.attendance.dto.AttendanceDtos.AttendanceSessionDetailDto;
import com.smartcampus.attendance.dto.AttendanceDtos.AttendanceSessionSummaryDto;
import com.smartcampus.attendance.dto.AttendanceDtos.StudentAttendanceSummaryDto;
import com.smartcampus.attendance.service.AttendanceStatisticsService;
import com.smartcampus.common.api.ApiResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only administrator attendance oversight and reporting endpoints.
 * Administrators cannot rewrite submitted attendance or modify original timestamps.
 */
@RestController
@RequestMapping("/api/v1/admin/attendance")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAttendanceController {

    private final AttendanceStatisticsService statisticsService;
    private final Clock clock;

    public AdminAttendanceController(AttendanceStatisticsService statisticsService, Clock clock) {
        this.statisticsService = statisticsService;
        this.clock = clock;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AdminAttendanceOverviewDto>> overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(statisticsService.getAdminOverview(fromDate, toDate), clock.instant()));
    }

    @GetMapping("/sessions")
    public ResponseEntity<ApiResponse<Page<AttendanceSessionSummaryDto>>> sessions(
            @RequestParam(required = false) UUID academicYearId,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID semesterId,
            @RequestParam(required = false) UUID sectionId,
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(required = false) UUID teacherId,
            @RequestParam(required = false) AttendanceSessionStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                statisticsService.searchAdminSessions(
                        academicYearId, departmentId, semesterId, sectionId, subjectId, teacherId,
                        status, fromDate, toDate, page, size),
                clock.instant()));
    }

    @GetMapping("/sessions/{id}")
    public ResponseEntity<ApiResponse<AttendanceSessionDetailDto>> sessionDetail(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(statisticsService.getAdminSessionDetail(id), clock.instant()));
    }

    @GetMapping("/students/{id}")
    public ResponseEntity<ApiResponse<StudentAttendanceSummaryDto>> studentSummary(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(statisticsService.getStudentSummary(id, null, null), clock.instant()));
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<List<AdminStudentAttendanceReportRowDto>>> reports(
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID sectionId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                statisticsService.getAdminStudentReport(departmentId, sectionId, fromDate, toDate),
                clock.instant()));
    }

    @GetMapping("/reports/export/csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID sectionId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) throws IOException {
        List<AdminStudentAttendanceReportRowDto> rows =
                statisticsService.getAdminStudentReport(departmentId, sectionId, fromDate, toDate);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=attendance_report.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(statisticsService.exportAdminReportCsv(rows));
    }

    @GetMapping("/reports/export/xlsx")
    public ResponseEntity<byte[]> exportXlsx(
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID sectionId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) throws IOException {
        List<AdminStudentAttendanceReportRowDto> rows =
                statisticsService.getAdminStudentReport(departmentId, sectionId, fromDate, toDate);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=attendance_report.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(statisticsService.exportAdminReportXlsx(rows));
    }
}
