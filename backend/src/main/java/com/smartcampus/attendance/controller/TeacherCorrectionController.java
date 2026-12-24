package com.smartcampus.attendance.controller;

import com.smartcampus.attendance.domain.CorrectionOrigin;
import com.smartcampus.attendance.domain.CorrectionRequestStatus;
import com.smartcampus.attendance.dto.AttendanceCorrectionDtos.CorrectionDecisionDto;
import com.smartcampus.attendance.service.AttendanceCorrectionService;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teacher/attendance")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherCorrectionController {

    private final AttendanceCorrectionService correctionService;
    private final Clock clock;

    public TeacherCorrectionController(AttendanceCorrectionService correctionService, Clock clock) {
        this.correctionService = correctionService;
        this.clock = clock;
    }

    @GetMapping("/correction-requests")
    public ResponseEntity<?> list(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) CorrectionRequestStatus status,
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(required = false) UUID sectionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                correctionService.getTeacherRequests(principal.getTeacherId(), status, subjectId, sectionId, page, size),
                clock.instant()));
    }

    @GetMapping("/correction-requests/{id}")
    public ResponseEntity<?> detail(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                correctionService.getTeacherRequest(id, principal.getTeacherId()),
                clock.instant()));
    }

    @PostMapping("/correction-requests/{id}/approve")
    public ResponseEntity<?> approve(
            @PathVariable UUID id,
            @Valid @RequestBody CorrectionDecisionDto req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                correctionService.approveRequest(id, principal.getTeacherId(), principal.getUsername(), req.reason()),
                clock.instant()));
    }

    @PostMapping("/correction-requests/{id}/reject")
    public ResponseEntity<?> reject(
            @PathVariable UUID id,
            @Valid @RequestBody CorrectionDecisionDto req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                correctionService.rejectRequest(id, principal.getTeacherId(), principal.getUsername(), req.reason()),
                clock.instant()));
    }

    @PostMapping("/records/{id}/correct")
    public ResponseEntity<?> directCorrect(
            @PathVariable UUID id,
            @Valid @RequestBody CorrectionDecisionDto req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                correctionService.correctAbsentToPresent(
                        id, principal.getTeacherId(), principal.getUsername(),
                        req.reason(), null, CorrectionOrigin.LECTURER_DIRECT),
                clock.instant()));
    }

    private ResponseEntity<ApiError> notLinked() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("PROFILE_NOT_FOUND", "Teacher profile not linked", List.of(), clock.instant()));
    }
}
