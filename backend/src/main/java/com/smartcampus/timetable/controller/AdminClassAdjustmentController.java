package com.smartcampus.timetable.controller;

import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.timetable.domain.AdjustmentStatus;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.AdjustmentPolicyDto;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.AdminAdjustmentDashboardDto;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.ClassAdjustmentDto;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.CreateAdjustmentRequest;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.DecisionRequest;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.UpdateAdjustmentPolicyRequest;
import com.smartcampus.timetable.service.ClassAdjustmentService;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/adjustments")
@PreAuthorize("hasRole('ADMIN')")
public class AdminClassAdjustmentController {

    private final ClassAdjustmentService adjustmentService;
    private final Clock clock;

    public AdminClassAdjustmentController(ClassAdjustmentService adjustmentService, Clock clock) {
        this.adjustmentService = adjustmentService;
        this.clock = clock;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<AdminAdjustmentDashboardDto>> dashboard() {
        return ResponseEntity.ok(ApiResponse.ok(adjustmentService.getAdminDashboard(), clock.instant()));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ClassAdjustmentDto>>> list(
            @RequestParam(required = false) AdjustmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(adjustmentService.listAdminRequests(status, page, size), clock.instant()));
    }

    @PatchMapping("/policy")
    public ResponseEntity<ApiResponse<AdjustmentPolicyDto>> updatePolicy(
            @Valid @RequestBody UpdateAdjustmentPolicyRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(adjustmentService.updatePolicy(req, admin.getUsername()), clock.instant()));
    }

    @PostMapping("/directed")
    public ResponseEntity<ApiResponse<ClassAdjustmentDto>> createDirected(
            @Valid @RequestBody CreateAdjustmentRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                adjustmentService.createAdminDirectedRequest(req, admin.getUsername()),
                clock.instant()));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<ClassAdjustmentDto>> approve(
            @PathVariable UUID id,
            @RequestBody(required = false) DecisionRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                adjustmentService.adminApproveRequest(id, admin.getUsername(), req != null ? req.note() : null),
                clock.instant()));
    }
}
