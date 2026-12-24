package com.smartcampus.notification.controller;

import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.dto.NotificationDtos.AdminNotificationOverviewDto;
import com.smartcampus.notification.dto.NotificationDtos.DeliveryAttemptViewDto;
import com.smartcampus.notification.dto.NotificationDtos.OutboxDeliveryViewDto;
import com.smartcampus.notification.service.NotificationCentreService;
import com.smartcampus.security.SmartCampusUserDetails;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/notifications")
@PreAuthorize("hasRole('ADMIN')")
public class AdminNotificationController {

    private final NotificationCentreService centreService;
    private final Clock clock;

    public AdminNotificationController(NotificationCentreService centreService, Clock clock) {
        this.centreService = centreService;
        this.clock = clock;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<AdminNotificationOverviewDto>> overview() {
        return ResponseEntity.ok(ApiResponse.ok(centreService.getAdminOverview(), clock.instant()));
    }

    @GetMapping("/deliveries")
    public ResponseEntity<ApiResponse<Page<OutboxDeliveryViewDto>>> deliveries(
            @RequestParam(required = false) NotificationChannel channel,
            @RequestParam(required = false) DeliveryStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                centreService.listDeliveries(channel, status, page, size),
                clock.instant()));
    }

    @GetMapping("/attempts")
    public ResponseEntity<ApiResponse<Page<DeliveryAttemptViewDto>>> attempts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(centreService.listRecentAttempts(page, size), clock.instant()));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<ApiResponse<OutboxDeliveryViewDto>> retry(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                centreService.retryDelivery(id, principal.getUsername()),
                clock.instant()));
    }
}
