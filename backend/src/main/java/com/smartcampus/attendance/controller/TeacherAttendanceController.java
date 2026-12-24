package com.smartcampus.attendance.controller;

import com.smartcampus.attendance.domain.AttendanceSessionStatus;
import com.smartcampus.attendance.dto.AttendanceDtos.AttendanceSessionDetailDto;
import com.smartcampus.attendance.dto.AttendanceDtos.AttendanceSessionSummaryDto;
import com.smartcampus.attendance.dto.AttendanceDtos.CreateSessionRequest;
import com.smartcampus.attendance.dto.AttendanceDtos.EligibleClassDto;
import com.smartcampus.attendance.dto.AttendanceDtos.SubmitAttendanceRequest;
import com.smartcampus.attendance.dto.AttendanceDtos.UpdateDraftRequest;
import com.smartcampus.attendance.service.AttendanceSessionService;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teacher/attendance")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherAttendanceController {

    private final AttendanceSessionService sessionService;
    private final Clock clock;

    public TeacherAttendanceController(AttendanceSessionService sessionService, Clock clock) {
        this.sessionService = sessionService;
        this.clock = clock;
    }

    @GetMapping("/eligible-classes")
    public ResponseEntity<?> eligibleClasses(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        List<EligibleClassDto> classes = sessionService.getEligibleClasses(principal.getTeacherId(), date);
        return ResponseEntity.ok(ApiResponse.ok(classes, clock.instant()));
    }

    @GetMapping("/sessions")
    public ResponseEntity<?> listSessions(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) AttendanceSessionStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        Page<AttendanceSessionSummaryDto> result = sessionService.listTeacherSessions(
                principal.getTeacherId(), status, fromDate, toDate, page, size);
        return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
    }

    @PostMapping("/sessions")
    public ResponseEntity<?> createOrOpenSession(
            @Valid @RequestBody CreateSessionRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        AttendanceSessionDetailDto detail = sessionService.openOrCreateSession(
                req, principal.getTeacherId(), principal.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(detail, clock.instant()));
    }

    @GetMapping("/sessions/{id}")
    public ResponseEntity<?> getSession(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                sessionService.getTeacherSessionDetail(id, principal.getTeacherId()), clock.instant()));
    }

    @PutMapping("/sessions/{id}/draft")
    public ResponseEntity<?> updateDraft(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateDraftRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                sessionService.updateDraft(id, req, principal.getTeacherId(), principal.getUsername()), clock.instant()));
    }

    @PostMapping("/sessions/{id}/submit")
    public ResponseEntity<?> submit(
            @PathVariable UUID id,
            @Valid @RequestBody SubmitAttendanceRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                sessionService.submitSession(id, req, principal.getTeacherId(), principal.getUsername()), clock.instant()));
    }

    private ResponseEntity<ApiError> notLinked() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("PROFILE_NOT_FOUND", "Teacher profile not linked", List.of(), clock.instant()));
    }
}
