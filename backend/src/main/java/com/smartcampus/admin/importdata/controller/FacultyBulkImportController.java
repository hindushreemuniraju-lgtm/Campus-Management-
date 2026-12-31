package com.smartcampus.admin.importdata.controller;

import com.smartcampus.admin.importdata.service.FacultyBulkImportService;
import com.smartcampus.admin.importdata.service.FacultyBulkImportService.AssignmentImportResult;
import com.smartcampus.admin.importdata.service.FacultyBulkImportService.AssignmentPreviewSummary;
import com.smartcampus.admin.importdata.service.FacultyBulkImportService.FacultyImportResult;
import com.smartcampus.admin.importdata.service.FacultyBulkImportService.FacultyPreviewSummary;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Bulk CSV/XLSX import endpoints for faculty accounts and faculty-subject assignments.
 */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class FacultyBulkImportController {

    private final FacultyBulkImportService importService;
    private final Clock clock;

    public FacultyBulkImportController(FacultyBulkImportService importService, Clock clock) {
        this.importService = importService;
        this.clock = clock;
    }

    @GetMapping("/teachers/import/template")
    public ResponseEntity<byte[]> downloadFacultyTemplate(@RequestParam(defaultValue = "csv") String format) {
        boolean xlsx = "xlsx".equalsIgnoreCase(format);
        byte[] bytes = importService.generateFacultyTemplate(format);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"faculty-import-template." + (xlsx ? "xlsx" : "csv") + "\"")
                .contentType(xlsx
                        ? MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        : MediaType.parseMediaType("text/csv"))
                .body(bytes);
    }

    @PostMapping(value = "/teachers/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> previewFacultyImport(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        try {
            FacultyPreviewSummary summary = importService.previewFacultyUpload(file, admin.getUserId(), admin.getUsername());
            return ResponseEntity.ok(ApiResponse.ok(summary, clock.instant()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_IMPORT_FILE", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @PostMapping("/teachers/import/{batchId}/confirm")
    public ResponseEntity<?> confirmFacultyImport(
            @PathVariable UUID batchId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        try {
            FacultyImportResult result = importService.confirmFacultyImport(batchId, admin.getUserId(), admin.getUsername());
            return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiError.of("FORBIDDEN", ex.getMessage(), List.of(), clock.instant()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("IMPORT_CONFIRM_ERROR", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @GetMapping("/teachers/import/{batchId}/errors.csv")
    public ResponseEntity<byte[]> downloadFacultyErrors(@PathVariable UUID batchId) {
        byte[] csv = importService.exportFacultyErrorReportCsv(batchId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"faculty-import-errors.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    @GetMapping("/faculty-assignments/import/template")
    public ResponseEntity<byte[]> downloadAssignmentTemplate(@RequestParam(defaultValue = "csv") String format) {
        boolean xlsx = "xlsx".equalsIgnoreCase(format);
        byte[] bytes = importService.generateAssignmentTemplate(format);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"faculty-assignments-template." + (xlsx ? "xlsx" : "csv") + "\"")
                .contentType(xlsx
                        ? MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        : MediaType.parseMediaType("text/csv"))
                .body(bytes);
    }

    @PostMapping(value = "/faculty-assignments/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> previewAssignmentImport(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        try {
            AssignmentPreviewSummary summary = importService.previewAssignmentUpload(file, admin.getUserId(), admin.getUsername());
            return ResponseEntity.ok(ApiResponse.ok(summary, clock.instant()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_IMPORT_FILE", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @PostMapping("/faculty-assignments/import/{batchId}/confirm")
    public ResponseEntity<?> confirmAssignmentImport(
            @PathVariable UUID batchId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        try {
            AssignmentImportResult result = importService.confirmAssignmentImport(batchId, admin.getUserId(), admin.getUsername());
            return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiError.of("FORBIDDEN", ex.getMessage(), List.of(), clock.instant()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("IMPORT_CONFIRM_ERROR", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @GetMapping("/faculty-assignments/import/{batchId}/errors.csv")
    public ResponseEntity<byte[]> downloadAssignmentErrors(@PathVariable UUID batchId) {
        byte[] csv = importService.exportAssignmentErrorReportCsv(batchId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"faculty-assignment-errors.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
