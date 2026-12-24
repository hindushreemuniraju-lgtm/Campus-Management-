package com.smartcampus.notification.controller;

import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.notification.domain.NotificationCategory;
import com.smartcampus.notification.dto.NotificationDtos.NotificationPreferenceItemDto;
import com.smartcampus.notification.dto.NotificationDtos.RegisterPushDeviceRequest;
import com.smartcampus.notification.dto.NotificationDtos.UnreadCountDto;
import com.smartcampus.notification.dto.NotificationDtos.UpdatePreferencesRequest;
import com.smartcampus.notification.dto.NotificationDtos.UserNotificationDto;
import com.smartcampus.notification.service.NotificationCentreService;
import com.smartcampus.notification.service.NotificationPreferenceService;
import com.smartcampus.security.SmartCampusUserDetails;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("isAuthenticated()")
public class NotificationController {

    private final NotificationCentreService centreService;
    private final NotificationPreferenceService preferenceService;
    private final Clock clock;

    public NotificationController(
            NotificationCentreService centreService,
            NotificationPreferenceService preferenceService,
            Clock clock
    ) {
        this.centreService = centreService;
        this.preferenceService = preferenceService;
        this.clock = clock;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<UserNotificationDto>>> inbox(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(required = false) NotificationCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                centreService.getInbox(principal.getUserId(), unreadOnly, category, page, size),
                clock.instant()));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<UnreadCountDto>> unreadCount(
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                centreService.getUnreadCount(principal.getUserId()),
                clock.instant()));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<ApiResponse<UserNotificationDto>> markRead(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                centreService.markRead(id, principal.getUserId()),
                clock.instant()));
    }

    @PostMapping("/read-all")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> markAllRead(
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        int updated = centreService.markAllRead(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.ok(Map.of("updated", updated), clock.instant()));
    }

    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<List<NotificationPreferenceItemDto>>> getPreferences(
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                preferenceService.getUserPreferences(principal.getUserId()),
                clock.instant()));
    }

    @PatchMapping("/preferences")
    public ResponseEntity<ApiResponse<List<NotificationPreferenceItemDto>>> updatePreferences(
            @Valid @RequestBody UpdatePreferencesRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                preferenceService.updatePreferences(principal.getUserId(), req),
                clock.instant()));
    }

    @PostMapping("/push-devices")
    public ResponseEntity<ApiResponse<Map<String, UUID>>> registerPushDevice(
            @Valid @RequestBody RegisterPushDeviceRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        UUID id = centreService.registerPushDevice(principal.getUserId(), req);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("deviceId", id), clock.instant()));
    }

    @DeleteMapping("/push-devices/{id}")
    public ResponseEntity<ApiResponse<Void>> revokePushDevice(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        centreService.revokePushDevice(principal.getUserId(), id);
        return ResponseEntity.ok(ApiResponse.ok(null, clock.instant()));
    }
}
