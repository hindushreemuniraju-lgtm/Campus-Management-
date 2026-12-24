package com.smartcampus.examination.controller;

import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentPolicyDto;
import com.smartcampus.examination.dto.ExaminationDtos.CreateAssessmentPolicyRequest;
import com.smartcampus.examination.dto.ExaminationDtos.PolicyCalculationPreviewDto;
import com.smartcampus.examination.dto.ExaminationDtos.PolicyPreviewSampleInput;
import com.smartcampus.examination.dto.ExaminationDtos.UpdateAssessmentPolicyRequest;
import com.smartcampus.examination.service.AssessmentPolicyService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/assessment-policies")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAssessmentPolicyController {

    private final AssessmentPolicyService policyService;
    private final Clock clock;

    public AdminAssessmentPolicyController(AssessmentPolicyService policyService, Clock clock) {
        this.policyService = policyService;
        this.clock = clock;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<AssessmentPolicyDto>>> list() {
        return ResponseEntity.ok(ApiResponse.ok(policyService.listPolicies(), clock.instant()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AssessmentPolicyDto>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(policyService.getPolicy(id), clock.instant()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AssessmentPolicyDto>> create(
            @Valid @RequestBody CreateAssessmentPolicyRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        AssessmentPolicyDto created = policyService.createPolicy(req, principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(created, clock.instant()));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<AssessmentPolicyDto>> updateDraft(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateAssessmentPolicyRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(policyService.updateDraftPolicy(id, req), clock.instant()));
    }

    @PostMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<AssessmentPolicyDto>> activate(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(policyService.activatePolicy(id, principal.getUsername()), clock.instant()));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<AssessmentPolicyDto>> archive(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(policyService.archivePolicy(id), clock.instant()));
    }

    @PostMapping("/{id}/preview")
    public ResponseEntity<ApiResponse<PolicyCalculationPreviewDto>> preview(
            @PathVariable UUID id,
            @Valid @RequestBody List<PolicyPreviewSampleInput> inputs
    ) {
        return ResponseEntity.ok(ApiResponse.ok(policyService.previewPolicyCalculation(id, inputs), clock.instant()));
    }
}
