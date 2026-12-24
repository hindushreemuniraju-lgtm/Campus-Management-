package com.smartcampus.attendance.controller;

import com.smartcampus.attendance.domain.CorrectionRequestStatus;
import com.smartcampus.attendance.dto.AttendanceCorrectionDtos.AdminCorrectionOverviewDto;
import com.smartcampus.attendance.dto.AttendanceCorrectionDtos.CorrectionAuditViewDto;
import com.smartcampus.attendance.dto.AttendanceCorrectionDtos.CorrectionRequestViewDto;
import com.smartcampus.attendance.service.AttendanceCorrectionService;
import com.smartcampus.common.api.ApiResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only administrator oversight for attendance correction requests and audit logs.
 * Administrators have zero approval, rejection, or override endpoints.
 */
@RestController
@RequestMapping("/api/v1/admin/attendance/corrections")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCorrectionController {

    private final AttendanceCorrectionService correctionService;
    private final Clock clock;

    public AdminCorrectionController(AttendanceCorrectionService correctionService, Clock clock) {
        this.correctionService = correctionService;
        this.clock = clock;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AdminCorrectionOverviewDto>> overview() {
        return ResponseEntity.ok(ApiResponse.ok(correctionService.getAdminOverview(), clock.instant()));
    }

    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<Page<CorrectionRequestViewDto>>> requests(
            @RequestParam(required = false) CorrectionRequestStatus status,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                correctionService.searchAdminRequests(status, departmentId, page, size), clock.instant()));
    }

    @GetMapping("/audit")
    public ResponseEntity<ApiResponse<Page<CorrectionAuditViewDto>>> audit(
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                correctionService.searchAdminAudit(departmentId, subjectId, page, size), clock.instant()));
    }

    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv() throws IOException {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=attendance_correction_audit.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(correctionService.exportAuditCsv());
    }

    @GetMapping("/export/xlsx")
    public ResponseEntity<byte[]> exportXlsx() throws IOException {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=attendance_correction_audit.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(correctionService.exportAuditXlsx());
    }
}
