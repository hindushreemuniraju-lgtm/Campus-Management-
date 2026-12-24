package com.smartcampus.admin.importdata.controller;

import com.smartcampus.admin.importdata.persistence.entity.StudentImportRowEntity;
import com.smartcampus.admin.importdata.service.StudentImportService;
import com.smartcampus.admin.importdata.service.StudentImportService.ImportCommitResult;
import com.smartcampus.admin.importdata.service.StudentImportService.ImportPreviewSummary;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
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

@RestController
@RequestMapping("/api/v1/admin/students/import")
@PreAuthorize("hasRole('ADMIN')")
public class StudentImportController {

    private final StudentImportService importService;
    private final Clock clock;

    public StudentImportController(StudentImportService importService, Clock clock) {
        this.importService = importService;
        this.clock = clock;
    }

    public record ImportRowDto(
            int rowNumber,
            String usn,
            String firstName,
            String lastName,
            String departmentCode,
            String academicYearLabel,
            Integer semesterNumber,
            String sectionName,
            boolean valid,
            String errorMessage
    ) {}

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> preview(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        try {
            ImportPreviewSummary summary = importService.previewUpload(file, admin.getUserId(), admin.getUsername());
            return ResponseEntity.ok(ApiResponse.ok(summary, clock.instant()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_IMPORT_FILE", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @GetMapping("/{batchId}/rows")
    public ResponseEntity<ApiResponse<Page<ImportRowDto>>> getRows(
            @PathVariable UUID batchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Page<ImportRowDto> rows = importService.getBatchRows(batchId, page, size)
                .map(this::toDto);
        return ResponseEntity.ok(ApiResponse.ok(rows, clock.instant()));
    }

    @PostMapping("/{batchId}/confirm")
    public ResponseEntity<?> confirm(
            @PathVariable UUID batchId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        try {
            ImportCommitResult result = importService.confirmImport(batchId, admin.getUserId(), admin.getUsername());
            return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiError.of("FORBIDDEN", ex.getMessage(), List.of(), clock.instant()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("IMPORT_CONFLICT", ex.getMessage(), List.of(), clock.instant()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("IMPORT_INVALID", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @GetMapping(value = "/{batchId}/errors.csv", produces = "text/csv")
    public ResponseEntity<String> downloadErrors(@PathVariable UUID batchId) {
        String csv = importService.buildErrorReportCsv(batchId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"import_errors_" + batchId + ".csv\"")
                .body(csv);
    }

    @GetMapping("/template")
    public ResponseEntity<byte[]> downloadTemplate(@RequestParam(defaultValue = "csv") String format) {
        byte[] bytes = importService.generateTemplate(format);
        boolean isXlsx = "xlsx".equalsIgnoreCase(format);
        String filename = isXlsx ? "students_template.xlsx" : "students_template.csv";
        MediaType mediaType = isXlsx
                ? MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                : MediaType.parseMediaType("text/csv");

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(bytes);
    }

    private ImportRowDto toDto(StudentImportRowEntity e) {
        return new ImportRowDto(
                e.getRowNumber(), e.getUsn(), e.getFirstName(), e.getLastName(),
                e.getDepartmentCode(), e.getAcademicYearLabel(), e.getSemesterNumber(),
                e.getSectionName(), e.isValid(), e.getErrorMessage()
        );
    }
}
