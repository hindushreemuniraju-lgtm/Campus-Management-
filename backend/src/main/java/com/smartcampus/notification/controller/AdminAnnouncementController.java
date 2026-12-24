package com.smartcampus.notification.controller;

import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.notification.dto.NotificationDtos.AnnouncementDto;
import com.smartcampus.notification.dto.NotificationDtos.CreateAnnouncementRequest;
import com.smartcampus.notification.dto.NotificationDtos.UpdateAnnouncementRequest;
import com.smartcampus.notification.service.AnnouncementService;
import com.smartcampus.security.SmartCampusUserDetails;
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
@RequestMapping("/api/v1/admin/announcements")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAnnouncementController {

    private final AnnouncementService announcementService;
    private final Clock clock;

    public AdminAnnouncementController(AnnouncementService announcementService, Clock clock) {
        this.announcementService = announcementService;
        this.clock = clock;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<AnnouncementDto>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(announcementService.listAnnouncements(page, size), clock.instant()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AnnouncementDto>> create(
            @Valid @RequestBody CreateAnnouncementRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                announcementService.createAnnouncement(req, principal.getUsername()),
                clock.instant()));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<AnnouncementDto>> updateDraft(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateAnnouncementRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(announcementService.updateDraft(id, req), clock.instant()));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<AnnouncementDto>> publish(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                announcementService.publishAnnouncement(id, principal.getUsername()),
                clock.instant()));
    }
}
