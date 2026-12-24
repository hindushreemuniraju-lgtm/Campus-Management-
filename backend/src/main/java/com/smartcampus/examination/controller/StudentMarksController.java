package com.smartcampus.examination.controller;

import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.examination.dto.ExaminationDtos.StudentMarksSummaryDto;
import com.smartcampus.examination.dto.ExaminationDtos.StudentPublishedAssessmentDto;
import com.smartcampus.examination.dto.ExaminationDtos.StudentSubjectMarksSummaryDto;
import com.smartcampus.examination.service.AcademicPerformanceService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/student/marks")
@PreAuthorize("hasRole('STUDENT')")
public class StudentMarksController {

    private final AcademicPerformanceService performanceService;
    private final Clock clock;

    public StudentMarksController(AcademicPerformanceService performanceService, Clock clock) {
        this.performanceService = performanceService;
        this.clock = clock;
    }

    @GetMapping("/summary")
    public ResponseEntity<?> summary(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) UUID academicYearId,
            @RequestParam(required = false) UUID semesterId
    ) {
        if (principal.getStudentId() == null) return notLinked();
        StudentMarksSummaryDto dto = performanceService.getStudentSummary(principal.getStudentId(), academicYearId, semesterId);
        return ResponseEntity.ok(ApiResponse.ok(dto, clock.instant()));
    }

    @GetMapping("/subjects")
    public ResponseEntity<?> subjects(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) UUID academicYearId,
            @RequestParam(required = false) UUID semesterId
    ) {
        if (principal.getStudentId() == null) return notLinked();
        List<StudentSubjectMarksSummaryDto> list = performanceService.getStudentSubjects(principal.getStudentId(), academicYearId, semesterId);
        return ResponseEntity.ok(ApiResponse.ok(list, clock.instant()));
    }

    @GetMapping("/history")
    public ResponseEntity<?> history(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) UUID academicYearId,
            @RequestParam(required = false) UUID semesterId,
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (principal.getStudentId() == null) return notLinked();
        Page<StudentPublishedAssessmentDto> result = performanceService.getStudentHistory(
                principal.getStudentId(), academicYearId, semesterId, subjectId, fromDate, toDate, page, size);
        return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
    }

    @GetMapping("/assessments/{id}")
    public ResponseEntity<?> assessmentDetail(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getStudentId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                performanceService.getStudentAssessmentMark(principal.getStudentId(), id), clock.instant()));
    }

    private ResponseEntity<ApiError> notLinked() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("PROFILE_NOT_FOUND", "Student profile not linked", List.of(), clock.instant()));
    }
}
