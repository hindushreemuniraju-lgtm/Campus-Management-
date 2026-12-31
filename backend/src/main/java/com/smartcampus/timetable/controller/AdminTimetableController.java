package com.smartcampus.timetable.controller;

import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.TimetableStatus;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ActivityPolicyDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UpdateActivityPolicyRequest;
import com.smartcampus.timetable.dto.TimetableDtos.ArchiveTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.ConfirmTimetableUploadRequest;
import com.smartcampus.timetable.dto.TimetableDtos.CreateReplacementDraftRequest;
import com.smartcampus.timetable.dto.TimetableDtos.CreateTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.PublishTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.ScheduleSlotDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableDetailDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableEntryDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableOverviewDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableSummaryDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableUploadPreviewDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableValidationResultDto;
import com.smartcampus.timetable.dto.TimetableDtos.UpdateDraftMetadataRequest;
import com.smartcampus.timetable.dto.TimetableDtos.UpsertEntryRequest;
import com.smartcampus.timetable.service.PortalTimetableService;
import com.smartcampus.timetable.service.TimetableImportService;
import com.smartcampus.timetable.service.TimetableManagementService;
import jakarta.validation.Valid;
import java.io.IOException;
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
@RequestMapping("/api/v1/admin/timetables")
@PreAuthorize("hasRole('ADMIN')")
public class AdminTimetableController {

    private final TimetableManagementService managementService;
    private final TimetableImportService importService;
    private final PortalTimetableService portalService;
    private final Clock clock;

    public AdminTimetableController(
            TimetableManagementService managementService,
            TimetableImportService importService,
            PortalTimetableService portalService,
            Clock clock
    ) {
        this.managementService = managementService;
        this.importService = importService;
        this.portalService = portalService;
        this.clock = clock;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<TimetableOverviewDto>> overview() {
        return ResponseEntity.ok(ApiResponse.ok(managementService.getOverview(), clock.instant()));
    }

    @GetMapping("/activity-policies")
    public ResponseEntity<ApiResponse<List<ActivityPolicyDto>>> listActivityPolicies() {
        return ResponseEntity.ok(ApiResponse.ok(managementService.listActivityPolicies(), clock.instant()));
    }

    @PatchMapping("/activity-policies/{classType}")
    public ResponseEntity<ApiResponse<ActivityPolicyDto>> updateActivityPolicy(
            @PathVariable ClassType classType,
            @Valid @RequestBody UpdateActivityPolicyRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                managementService.updateActivityPolicy(classType, req, admin.getUsername()), clock.instant()));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<TimetableSummaryDto>>> list(
            @RequestParam(required = false) UUID academicYearId,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID semesterId,
            @RequestParam(required = false) UUID sectionId,
            @RequestParam(required = false) TimetableStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                managementService.listTimetables(academicYearId, departmentId, semesterId, sectionId, status, page, size),
                clock.instant()
        ));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TimetableSummaryDto>> create(
            @Valid @RequestBody CreateTimetableRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(managementService.createDraft(req, admin.getUsername()), clock.instant()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TimetableDetailDto>> detail(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(managementService.getDetail(id), clock.instant()));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<TimetableSummaryDto>> updateDraftMetadata(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateDraftMetadataRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                managementService.updateDraftMetadata(id, req, admin.getUsername()), clock.instant()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteDraft(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        managementService.deleteDraft(id, admin.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(null, clock.instant()));
    }

    @GetMapping("/{id}/versions")
    public ResponseEntity<ApiResponse<List<TimetableSummaryDto>>> versions(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(managementService.listVersionHistory(id), clock.instant()));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<TimetableSummaryDto>> archive(
            @PathVariable UUID id,
            @RequestBody(required = false) ArchiveTimetableRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                managementService.archive(id, req, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/{id}/create-replacement-draft")
    public ResponseEntity<ApiResponse<TimetableSummaryDto>> createReplacementDraft(
            @PathVariable UUID id,
            @RequestBody(required = false) CreateReplacementDraftRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(managementService.createReplacementDraft(id, req, admin.getUsername()), clock.instant()));
    }

    @DeleteMapping("/upload-batches/{batchId}")
    public ResponseEntity<ApiResponse<Void>> discardUploadBatch(
            @PathVariable UUID batchId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        managementService.discardUploadBatch(batchId, admin.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(null, clock.instant()));
    }

    @PostMapping("/{id}/entries")
    public ResponseEntity<ApiResponse<TimetableEntryDto>> addEntry(
            @PathVariable UUID id,
            @Valid @RequestBody UpsertEntryRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(managementService.addEntry(id, req, admin.getUsername()), clock.instant()));
    }

    @PatchMapping("/{id}/entries/{entryId}")
    public ResponseEntity<ApiResponse<TimetableEntryDto>> updateEntry(
            @PathVariable UUID id,
            @PathVariable UUID entryId,
            @Valid @RequestBody UpsertEntryRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                managementService.updateEntry(id, entryId, req, admin.getUsername()), clock.instant()));
    }

    @DeleteMapping("/{id}/entries/{entryId}")
    public ResponseEntity<ApiResponse<Void>> deleteEntry(
            @PathVariable UUID id,
            @PathVariable UUID entryId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        managementService.deleteEntry(id, entryId, admin.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(null, clock.instant()));
    }

    @PostMapping("/{id}/validate")
    public ResponseEntity<ApiResponse<TimetableValidationResultDto>> validate(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(managementService.validateDraft(id), clock.instant()));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<TimetableSummaryDto>> publish(
            @PathVariable UUID id,
            @RequestBody(required = false) PublishTimetableRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(managementService.publish(id, req, admin.getUsername()), clock.instant()));
    }

    @PostMapping(value = "/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<TimetableUploadPreviewDto>> previewImport(
            @RequestParam("file") MultipartFile file,
            @RequestParam("academicYearId") UUID academicYearId,
            @RequestParam("departmentId") UUID departmentId,
            @RequestParam("semesterId") UUID semesterId,
            @RequestParam("sectionId") UUID sectionId,
            @RequestParam("effectiveFrom") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveFrom,
            @RequestParam("effectiveTo") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveTo,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                importService.previewUpload(file, academicYearId, departmentId, semesterId, sectionId, effectiveFrom, effectiveTo, admin.getUsername()),
                clock.instant()
        ));
    }

    @PostMapping("/import/confirm")
    public ResponseEntity<ApiResponse<TimetableSummaryDto>> confirmImport(
            @Valid @RequestBody ConfirmTimetableUploadRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(importService.confirmUpload(req, admin.getUsername()), clock.instant()));
    }

    @GetMapping("/import/template")
    public ResponseEntity<byte[]> downloadImportTemplateAlias(
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "csv") String format
    ) throws IOException {
        if ("xlsx".equalsIgnoreCase(format)) {
            return downloadXlsxTemplate();
        }
        return downloadCsvTemplate();
    }

    @GetMapping("/templates/csv")
    public ResponseEntity<byte[]> downloadCsvTemplate() throws IOException {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=timetable_template.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(importService.generateCsvTemplate());
    }

    @GetMapping("/templates/xlsx")
    public ResponseEntity<byte[]> downloadXlsxTemplate() throws IOException {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=timetable_template.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(importService.generateExcelTemplate());
    }

    @GetMapping("/{id}/export/csv")
    public ResponseEntity<byte[]> exportCsv(@PathVariable UUID id) throws IOException {
        TimetableDetailDto detail = managementService.getDetail(id);
        TimetableSummaryDto s = detail.summary();
        String title = s.departmentCode() + " " + s.academicYearLabel() + " Sem " + s.semesterNumber() + " Sec " + s.sectionName() + " v" + s.versionNumber();
        List<ScheduleSlotDto> slots = toSlots(detail);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=timetable_v" + s.versionNumber() + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(portalService.exportSlotsCsv(title, slots));
    }

    @GetMapping("/{id}/export/xlsx")
    public ResponseEntity<byte[]> exportXlsx(@PathVariable UUID id) throws IOException {
        TimetableDetailDto detail = managementService.getDetail(id);
        TimetableSummaryDto s = detail.summary();
        String title = s.departmentCode() + " " + s.academicYearLabel() + " Sem " + s.semesterNumber() + " Sec " + s.sectionName() + " v" + s.versionNumber();
        List<ScheduleSlotDto> slots = toSlots(detail);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=timetable_v" + s.versionNumber() + ".xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(portalService.exportSlotsXlsx(title, slots));
    }

    private List<ScheduleSlotDto> toSlots(TimetableDetailDto detail) {
        TimetableSummaryDto sum = detail.summary();
        return detail.entries().stream()
                .map(e -> new ScheduleSlotDto(
                        e.id(), sum.id(), e.facultyAssignmentId(), e.dayOfWeek(),
                        e.periodNumber(), e.periodLabel(), PeriodType.TEACHING,
                        e.startTime(), e.endTime(), e.subjectCode(), e.subjectName(),
                        e.classType(), e.roomCode(), e.roomName(), "", e.teacherName(),
                        e.facultyId(), sum.departmentCode(), sum.semesterNumber(),
                        sum.sectionName(), false, false, false, null, null, null, null,
                        e.coFacultyLabels(), e.blockStartTime(), e.blockEndTime()))
                .toList();
    }
}
