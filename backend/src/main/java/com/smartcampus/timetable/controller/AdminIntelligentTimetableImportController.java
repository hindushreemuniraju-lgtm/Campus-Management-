package com.smartcampus.timetable.controller;

import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoAssignFacultyResultDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoResolveApplyRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoResolveApplyResultDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoResolvePreviewDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.TimetableFacultyContextDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.BulkResolveAllRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.BulkResolveRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.CreateMissingAssignmentsRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.CreateTimetableAliasRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportJobDetailDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportJobSummaryDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.PeriodMismatchResolutionRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.TimetableAliasDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UpdateImportContextRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UpdateImportEntryRequest;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableSummaryDto;
import com.smartcampus.timetable.service.importer.IntelligentTimetableImportService;
import com.smartcampus.timetable.service.importer.TimetableAutoResolveService;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/timetables/intelligent-import")
@PreAuthorize("hasRole('ADMIN')")
public class AdminIntelligentTimetableImportController {

    private final IntelligentTimetableImportService importService;
    private final TimetableAutoResolveService autoResolveService;
    private final Clock clock;

    public AdminIntelligentTimetableImportController(
            IntelligentTimetableImportService importService,
            TimetableAutoResolveService autoResolveService,
            Clock clock
    ) {
        this.importService = importService;
        this.autoResolveService = autoResolveService;
        this.clock = clock;
    }

    @PostMapping(value = "/jobs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> uploadAndExtract(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) UUID academicYearId,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID semesterId,
            @RequestParam(required = false) UUID sectionId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveTo,
            @RequestParam(required = false) String selectedPages,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        ImportJobDetailDto created = importService.submitImportJob(
                file, academicYearId, departmentId, semesterId, sectionId,
                effectiveFrom, effectiveTo, selectedPages, admin.getUsername(), false
        );
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.ok(created, clock.instant()));
    }

    @GetMapping("/jobs")
    public ResponseEntity<ApiResponse<Page<ImportJobSummaryDto>>> listJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.listJobs(page, size), clock.instant()));
    }

    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> getJob(@PathVariable UUID jobId) {
        return ResponseEntity.ok(ApiResponse.ok(importService.getJobDetail(jobId), clock.instant()));
    }

    @GetMapping("/jobs/{jobId}/source")
    public ResponseEntity<byte[]> viewSource(@PathVariable UUID jobId) {
        byte[] data = importService.loadSourceDocument(jobId);
        String mime = importService.getJobMimeType(jobId);
        return ResponseEntity.ok()
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .contentType(MediaType.parseMediaType(mime))
                .body(data);
    }

    @PatchMapping("/jobs/{jobId}/context")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> updateContext(
            @PathVariable UUID jobId,
            @RequestBody UpdateImportContextRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                importService.updateContext(jobId, req, admin != null ? admin.getUsername() : "SYSTEM"),
                clock.instant()
        ));
    }

    @PatchMapping("/jobs/{jobId}/entries/{entryId}")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> updateEntry(
            @PathVariable UUID jobId,
            @PathVariable UUID entryId,
            @RequestBody UpdateImportEntryRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                importService.updateEntry(jobId, entryId, req, admin.getUsername()),
                clock.instant()
        ));
    }

    @PostMapping("/jobs/{jobId}/entries")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> addEntry(
            @PathVariable UUID jobId,
            @RequestBody UpdateImportEntryRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                importService.addManualEntry(jobId, req, admin.getUsername()),
                clock.instant()
        ));
    }

    @DeleteMapping("/jobs/{jobId}/entries/{entryId}")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> deleteEntry(
            @PathVariable UUID jobId,
            @PathVariable UUID entryId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.deleteEntry(jobId, entryId), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/cancel")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> cancelJob(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.cancelJob(jobId, admin.getUsername()), clock.instant()));
    }

    @DeleteMapping("/jobs/{jobId}")
    public ResponseEntity<ApiResponse<Void>> discardJob(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        importService.discardJob(jobId, admin.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(null, clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/retry")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> retryJob(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.retryJob(jobId, admin.getUsername()), clock.instant()));
    }

    public record ReprocessJobRequest(
            Integer rotationDegrees,
            Double cropX,
            Double cropY,
            Double cropWidth,
            Double cropHeight
    ) {}

    @PostMapping("/jobs/{jobId}/reprocess")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> reprocessJob(
            @PathVariable UUID jobId,
            @RequestBody(required = false) ReprocessJobRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        int rot = req != null && req.rotationDegrees() != null ? req.rotationDegrees() : 0;
        com.smartcampus.timetable.service.importer.TimetableDocumentExtractor.CropRegion crop =
                (req != null && req.cropWidth() != null && req.cropHeight() != null)
                        ? new com.smartcampus.timetable.service.importer.TimetableDocumentExtractor.CropRegion(
                                req.cropX() != null ? req.cropX() : 0.0,
                                req.cropY() != null ? req.cropY() : 0.0,
                                req.cropWidth(),
                                req.cropHeight())
                        : null;
        return ResponseEntity.ok(ApiResponse.ok(importService.reprocessJob(jobId, rot, crop, admin.getUsername()), clock.instant()));
    }

    @GetMapping("/jobs/{jobId}/faculty-context")
    public ResponseEntity<ApiResponse<TimetableFacultyContextDto>> getFacultyContext(@PathVariable UUID jobId) {
        return ResponseEntity.ok(ApiResponse.ok(autoResolveService.getFacultyContext(jobId), clock.instant()));
    }

    @GetMapping("/jobs/{jobId}/missing-faculty-template")
    public ResponseEntity<byte[]> downloadMissingFacultyTemplate(
            @PathVariable UUID jobId,
            @RequestParam(defaultValue = "xlsx") String format
    ) {
        boolean xlsx = "xlsx".equalsIgnoreCase(format);
        byte[] bytes = autoResolveService.generateMissingFacultyTemplate(jobId, format);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"missing-faculty-from-timetable." + (xlsx ? "xlsx" : "csv") + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(xlsx
                        ? MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        : MediaType.parseMediaType("text/csv"))
                .body(bytes);
    }

    @PostMapping("/jobs/{jobId}/auto-assign-faculty")
    public ResponseEntity<ApiResponse<AutoAssignFacultyResultDto>> autoAssignFaculty(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                autoResolveService.autoAssignFaculty(jobId, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/auto-resolve/preview")
    public ResponseEntity<ApiResponse<AutoResolvePreviewDto>> previewAutoResolve(
            @PathVariable UUID jobId,
            @RequestParam(defaultValue = "false") boolean freshAnalysis
    ) {
        return ResponseEntity.ok(ApiResponse.ok(autoResolveService.previewAutoResolve(jobId, freshAnalysis), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/auto-resolve/apply")
    public ResponseEntity<ApiResponse<AutoResolveApplyResultDto>> applyAutoResolve(
            @PathVariable UUID jobId,
            @RequestBody(required = false) AutoResolveApplyRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                autoResolveService.applyAutoResolve(jobId, req, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/revalidate")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> revalidateJob(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.revalidateJob(jobId, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/bulk-resolve")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> bulkResolve(
            @PathVariable UUID jobId,
            @Valid @RequestBody BulkResolveRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.bulkResolve(jobId, req, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/bulk-resolve-all")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> bulkResolveAll(
            @PathVariable UUID jobId,
            @Valid @RequestBody BulkResolveAllRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.bulkResolveAll(jobId, req, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/create-missing-assignments")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> createMissingAssignments(
            @PathVariable UUID jobId,
            @Valid @RequestBody CreateMissingAssignmentsRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.createMissingAssignments(jobId, req, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/resolve-period-mismatch")
    public ResponseEntity<ApiResponse<ImportJobDetailDto>> resolvePeriodMismatch(
            @PathVariable UUID jobId,
            @Valid @RequestBody PeriodMismatchResolutionRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.resolvePeriodMismatch(jobId, req, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/save-draft")
    public ResponseEntity<ApiResponse<TimetableSummaryDto>> saveDraft(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.saveDraft(jobId, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/jobs/{jobId}/publish")
    public ResponseEntity<ApiResponse<TimetableSummaryDto>> publish(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(importService.publishJob(jobId, admin.getUsername()), clock.instant()));
    }

    @GetMapping("/aliases")
    public ResponseEntity<ApiResponse<List<TimetableAliasDto>>> listAliases() {
        return ResponseEntity.ok(ApiResponse.ok(importService.listAliases(), clock.instant()));
    }

    @PostMapping("/aliases")
    public ResponseEntity<ApiResponse<TimetableAliasDto>> createAlias(
            @Valid @RequestBody CreateTimetableAliasRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(importService.createAlias(req, admin.getUsername()), clock.instant()));
    }

    @DeleteMapping("/aliases/{aliasId}")
    public ResponseEntity<ApiResponse<Void>> deleteAlias(@PathVariable UUID aliasId) {
        importService.deleteAlias(aliasId);
        return ResponseEntity.ok(ApiResponse.ok(null, clock.instant()));
    }
}
