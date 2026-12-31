package com.smartcampus.timetable.controller;

import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.ClassAdjustmentDto;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.CreateAdjustmentRequest;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.DecisionRequest;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.TeacherOptionDto;
import com.smartcampus.timetable.service.ClassAdjustmentService;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/teacher/adjustments")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherClassAdjustmentController {

    private final ClassAdjustmentService adjustmentService;
    private final Clock clock;

    public TeacherClassAdjustmentController(ClassAdjustmentService adjustmentService, Clock clock) {
        this.adjustmentService = adjustmentService;
        this.clock = clock;
    }

    @GetMapping("/incoming")
    public ResponseEntity<ApiResponse<List<ClassAdjustmentDto>>> incoming(
            @AuthenticationPrincipal SmartCampusUserDetails user
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                adjustmentService.listIncoming(requireTeacherId(user)), clock.instant()));
    }

    @GetMapping("/outgoing")
    public ResponseEntity<ApiResponse<List<ClassAdjustmentDto>>> outgoing(
            @AuthenticationPrincipal SmartCampusUserDetails user
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                adjustmentService.listOutgoing(requireTeacherId(user)), clock.instant()));
    }

    @GetMapping("/teachers")
    public ResponseEntity<ApiResponse<List<TeacherOptionDto>>> teachers() {
        return ResponseEntity.ok(ApiResponse.ok(adjustmentService.listActiveTeachers(), clock.instant()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ClassAdjustmentDto>> create(
            @Valid @RequestBody CreateAdjustmentRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                adjustmentService.createFacultyRequest(req, requireTeacherId(user), user.getUsername()),
                clock.instant()));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<ApiResponse<ClassAdjustmentDto>> accept(
            @PathVariable UUID id,
            @RequestBody(required = false) DecisionRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails user
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                adjustmentService.acceptRequest(id, requireTeacherId(user), user.getUsername(), req != null ? req.note() : null),
                clock.instant()));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<ClassAdjustmentDto>> reject(
            @PathVariable UUID id,
            @RequestBody(required = false) DecisionRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails user
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                adjustmentService.rejectRequest(id, requireTeacherId(user), user.getUsername(), req != null ? req.note() : null),
                clock.instant()));
    }

    @PostMapping("/{id}/withdraw")
    public ResponseEntity<ApiResponse<ClassAdjustmentDto>> withdraw(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails user
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                adjustmentService.withdrawRequest(id, requireTeacherId(user), user.getUsername()),
                clock.instant()));
    }

    private UUID requireTeacherId(SmartCampusUserDetails user) {
        if (user.getTeacherId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Teacher profile required");
        }
        return user.getTeacherId();
    }
}
