package com.smartcampus.examination.controller;

import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.examination.dto.ExaminationDtos.AmendPublishedMarkRequest;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentDetailDto;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentPolicyDto;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentSummaryDto;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentValidationResultDto;
import com.smartcampus.examination.dto.ExaminationDtos.CreateAssessmentRequest;
import com.smartcampus.examination.dto.ExaminationDtos.PublishAssessmentRequest;
import com.smartcampus.examination.dto.ExaminationDtos.SaveDraftMarksRequest;
import com.smartcampus.examination.service.AssessmentManagementService;
import com.smartcampus.examination.service.AssessmentPolicyService;
import com.smartcampus.examination.service.MarksAmendmentService;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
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
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/teacher/assessments")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherAssessmentController {

    private final AssessmentManagementService assessmentService;
    private final AssessmentPolicyService policyService;
    private final MarksAmendmentService amendmentService;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final Clock clock;

    public TeacherAssessmentController(
            AssessmentManagementService assessmentService,
            AssessmentPolicyService policyService,
            MarksAmendmentService amendmentService,
            FacultyAssignmentJpaRepository assignmentRepository,
            Clock clock
    ) {
        this.assessmentService = assessmentService;
        this.policyService = policyService;
        this.amendmentService = amendmentService;
        this.assignmentRepository = assignmentRepository;
        this.clock = clock;
    }

    @GetMapping
    public ResponseEntity<?> list(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        Page<AssessmentSummaryDto> result = assessmentService.listTeacherAssessments(principal.getTeacherId(), page, size);
        return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
    }

    @GetMapping("/applicable-policy")
    public ResponseEntity<?> applicablePolicy(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam UUID facultyAssignmentId
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        FacultyAssignmentEntity assignment = assignmentRepository.findById(facultyAssignmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Faculty assignment not found"));
        if (!assignment.getTeacher().getId().equals(principal.getTeacherId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment belongs to another lecturer");
        }
        AssessmentPolicyDto dto = policyService.resolveActivePolicy(
                        assignment.getAcademicYear().getId(),
                        assignment.getDepartment().getId(),
                        assignment.getSubject().getSubjectType())
                .map(policyService::toDto)
                .orElse(null);
        return ResponseEntity.ok(ApiResponse.ok(dto, clock.instant()));
    }

    @PostMapping
    public ResponseEntity<?> create(
            @Valid @RequestBody CreateAssessmentRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        AssessmentDetailDto created = assessmentService.createAssessment(
                req, principal.getTeacherId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(created, clock.instant()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> detail(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                assessmentService.getTeacherAssessmentDetail(id, principal.getTeacherId()), clock.instant()));
    }

    @PutMapping("/{id}/draft")
    public ResponseEntity<?> saveDraft(
            @PathVariable UUID id,
            @Valid @RequestBody SaveDraftMarksRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                assessmentService.saveDraftMarks(id, req, principal.getTeacherId()), clock.instant()));
    }

    @PostMapping("/{id}/validate")
    public ResponseEntity<?> validate(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        AssessmentValidationResultDto res = assessmentService.validateAssessmentForPublication(id, principal.getTeacherId());
        return ResponseEntity.ok(ApiResponse.ok(res, clock.instant()));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<?> publish(
            @PathVariable UUID id,
            @Valid @RequestBody PublishAssessmentRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                assessmentService.publishAssessment(id, req, principal.getTeacherId(), principal.getUsername()),
                clock.instant()));
    }

    @PostMapping("/{id}/amend")
    public ResponseEntity<?> amend(
            @PathVariable UUID id,
            @Valid @RequestBody AmendPublishedMarkRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        if (principal.getTeacherId() == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(
                amendmentService.amendPublishedMark(id, req, principal.getTeacherId(), principal.getUsername()),
                clock.instant()));
    }

    private ResponseEntity<ApiError> notLinked() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("PROFILE_NOT_FOUND", "Teacher profile not linked", List.of(), clock.instant()));
    }
}
