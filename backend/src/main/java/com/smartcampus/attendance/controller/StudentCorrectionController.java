package com.smartcampus.attendance.controller;

import com.smartcampus.attendance.domain.CorrectionRequestStatus;
import com.smartcampus.attendance.dto.AttendanceCorrectionDtos.CreateCorrectionRequestDto;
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
@RequestMapping("/api/v1/student/attendance/correction-requests")
@PreAuthorize("hasRole('STUDENT')")
public class StudentCorrectionController {

    private final AttendanceCorrectionService correctionService;
    private final Clock clock;

    public StudentCorrectionController(AttendanceCorrectionService correctionService, Clock clock) {
        this.correctionService = correctionService;
        this.clock = clock;
    }

    @PostMapping
    public ResponseEntity<?> create(
            @Valid @RequestBody CreateCorrectionRequestDto req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getStudentId() == null) return notLinked();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                correctionService.createStudentRequest(principal.getStudentId(), principal.getUsername(), req),
                clock.instant()));
    }

    @GetMapping
    public ResponseEntity<?> list(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) CorrectionRequestStatus status,
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (principal.getStudentId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                correctionService.getStudentRequests(principal.getStudentId(), status, subjectId, page, size),
                clock.instant()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> detail(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getStudentId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                correctionService.getStudentRequest(id, principal.getStudentId()),
                clock.instant()));
    }

    private ResponseEntity<ApiError> notLinked() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("PROFILE_NOT_FOUND", "Student profile not linked", List.of(), clock.instant()));
    }
}
