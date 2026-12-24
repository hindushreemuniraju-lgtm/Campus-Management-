package com.smartcampus.examination.controller;

import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.examination.dto.ExaminationDtos.MarksUploadPreviewDto;
import com.smartcampus.examination.service.MarksImportService;
import com.smartcampus.security.SmartCampusUserDetails;
import java.io.IOException;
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

@RestController
@RequestMapping("/api/v1/teacher/assessments/{id}/import")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherMarksImportController {

    private final MarksImportService importService;
    private final Clock clock;

    public TeacherMarksImportController(MarksImportService importService, Clock clock) {
        this.importService = importService;
        this.clock = clock;
    }

    @GetMapping("/template/csv")
    public ResponseEntity<?> downloadCsvTemplate(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) throws IOException {
        if (principal.getTeacherId() == null) return notLinked();
        byte[] bytes = importService.generateCsvTemplate(id, principal.getTeacherId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=marks-template-" + id + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(bytes);
    }

    @GetMapping("/template/xlsx")
    public ResponseEntity<?> downloadXlsxTemplate(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) throws IOException {
        if (principal.getTeacherId() == null) return notLinked();
        byte[] bytes = importService.generateXlsxTemplate(id, principal.getTeacherId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=marks-template-" + id + ".xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @PostMapping("/preview")
    public ResponseEntity<?> preview(
            @PathVariable UUID id,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) throws IOException {
        if (principal.getTeacherId() == null) return notLinked();
        MarksUploadPreviewDto preview = importService.previewUpload(id, file, principal.getTeacherId());
        return ResponseEntity.ok(ApiResponse.ok(preview, clock.instant()));
    }

    @PostMapping("/confirm")
    public ResponseEntity<?> confirm(
            @PathVariable UUID id,
            @RequestParam UUID batchId,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) throws IOException {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                importService.confirmUpload(id, batchId, principal.getTeacherId()), clock.instant()));
    }

    private ResponseEntity<ApiError> notLinked() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("PROFILE_NOT_FOUND", "Teacher profile not linked", List.of(), clock.instant()));
    }
}
