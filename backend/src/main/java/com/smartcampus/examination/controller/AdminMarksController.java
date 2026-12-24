package com.smartcampus.examination.controller;

import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.examination.domain.AssessmentStatus;
import com.smartcampus.examination.dto.ExaminationDtos.AdminMarksOverviewDto;
import com.smartcampus.examination.dto.ExaminationDtos.AdminStudentMarksReportRowDto;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentSummaryDto;
import com.smartcampus.examination.dto.ExaminationDtos.MarksAmendmentAuditDto;
import com.smartcampus.examination.dto.ExaminationDtos.StudentMarksSummaryDto;
import com.smartcampus.examination.service.AcademicPerformanceService;
import com.smartcampus.examination.service.MarksAmendmentService;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/marks")
@PreAuthorize("hasRole('ADMIN')")
public class AdminMarksController {

    private final AcademicPerformanceService performanceService;
    private final MarksAmendmentService amendmentService;
    private final Clock clock;

    public AdminMarksController(
            AcademicPerformanceService performanceService,
            MarksAmendmentService amendmentService,
            Clock clock
    ) {
        this.performanceService = performanceService;
        this.amendmentService = amendmentService;
        this.clock = clock;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AdminMarksOverviewDto>> overview() {
        return ResponseEntity.ok(ApiResponse.ok(performanceService.getAdminOverview(), clock.instant()));
    }

    @GetMapping("/assessments")
    public ResponseEntity<ApiResponse<Page<AssessmentSummaryDto>>> assessments(
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID semesterId,
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(required = false) AssessmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                performanceService.searchAdminAssessments(departmentId, semesterId, subjectId, status, page, size),
                clock.instant()));
    }

    @GetMapping("/reports")
    public ResponseEntity<ApiResponse<List<AdminStudentMarksReportRowDto>>> reports(
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID semesterId,
            @RequestParam(required = false) UUID subjectId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                performanceService.getAdminStudentReport(departmentId, semesterId, subjectId),
                clock.instant()));
    }

    @GetMapping("/students/{id}")
    public ResponseEntity<ApiResponse<StudentMarksSummaryDto>> studentDetail(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(
                performanceService.getStudentSummary(id, null, null),
                clock.instant()));
    }

    @GetMapping("/audit")
    public ResponseEntity<ApiResponse<Page<MarksAmendmentAuditDto>>> audit(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(amendmentService.listAdminAudit(page, size), clock.instant()));
    }

    @GetMapping("/reports/export/csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID semesterId,
            @RequestParam(required = false) UUID subjectId
    ) throws IOException {
        List<AdminStudentMarksReportRowDto> rows = performanceService.getAdminStudentReport(departmentId, semesterId, subjectId);
        byte[] bytes = performanceService.exportAdminMarksCsv(rows);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=smartcampus-marks-report.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(bytes);
    }

    @GetMapping("/reports/export/xlsx")
    public ResponseEntity<byte[]> exportXlsx(
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID semesterId,
            @RequestParam(required = false) UUID subjectId
    ) throws IOException {
        List<AdminStudentMarksReportRowDto> rows = performanceService.getAdminStudentReport(departmentId, semesterId, subjectId);
        byte[] bytes = performanceService.exportAdminMarksXlsx(rows);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=smartcampus-marks-report.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }
}
