package com.smartcampus.attendance.controller;

import com.smartcampus.attendance.dto.AttendanceDtos.StudentAttendanceRecordDto;
import com.smartcampus.attendance.service.AttendanceStatisticsService;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.AttendanceStatus;
import com.smartcampus.security.SmartCampusUserDetails;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/student/attendance")
@PreAuthorize("hasRole('STUDENT')")
public class StudentAttendanceController {

    private final AttendanceStatisticsService statisticsService;
    private final Clock clock;

    public StudentAttendanceController(AttendanceStatisticsService statisticsService, Clock clock) {
        this.statisticsService = statisticsService;
        this.clock = clock;
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) UUID academicYearId,
            @RequestParam(required = false) UUID semesterId
    ) {
        if (principal.getStudentId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                statisticsService.getStudentSummary(principal.getStudentId(), academicYearId, semesterId),
                clock.instant()));
    }

    @GetMapping("/subjects")
    public ResponseEntity<?> subjects(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) UUID academicYearId,
            @RequestParam(required = false) UUID semesterId
    ) {
        if (principal.getStudentId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                statisticsService.getStudentSubjects(principal.getStudentId(), academicYearId, semesterId),
                clock.instant()));
    }

    @GetMapping("/history")
    public ResponseEntity<?> history(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(required = false) AttendanceStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (principal.getStudentId() == null) return notLinked();
        Page<StudentAttendanceRecordDto> result = statisticsService.getStudentHistory(
                principal.getStudentId(), subjectId, status, fromDate, toDate, page, size);
        return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
    }

    private ResponseEntity<ApiError> notLinked() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("PROFILE_NOT_FOUND", "Student profile not linked", List.of(), clock.instant()));
    }
}
