package com.smartcampus.admin.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.AccountActivationTokenEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.AccountActivationTokenJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.auth.service.AuthService;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import com.smartcampus.notification.persistence.repository.NotificationOutboxJpaRepository;
import com.smartcampus.security.SmartCampusUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrator activation management, email outbox monitoring, bulk resend,
 * failed delivery retry, and admin-only local email preview.
 */
@RestController
@RequestMapping("/api/v1/admin/accounts/activations")
@PreAuthorize("hasRole('ADMIN')")
public class AdminActivationController {

    private final UserJpaRepository userRepository;
    private final AccountActivationTokenJpaRepository tokenRepository;
    private final NotificationOutboxJpaRepository outboxRepository;
    private final AuthService authService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Value("${smartcampus.security.expose-dev-tokens:true}")
    private boolean exposeDevTokens = true;

    public AdminActivationController(
            UserJpaRepository userRepository,
            AccountActivationTokenJpaRepository tokenRepository,
            NotificationOutboxJpaRepository outboxRepository,
            AuthService authService,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.outboxRepository = outboxRepository;
        this.authService = authService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public record ActivationDashboardSummary(
            long totalAccounts,
            long activeAccounts,
            long pendingActivationAccounts,
            long expiredInvitations,
            long emailPending,
            long emailDelivered,
            long emailFailed
    ) {}

    public record ActivationAccountRow(
            UUID userId,
            String loginIdentifier,
            AccountStatus accountStatus,
            String role,
            Instant tokenExpiresAt,
            boolean invitationExpired,
            DeliveryStatus emailDeliveryStatus,
            String emailLastError
    ) {}

    public record BulkResendRequest(@NotEmpty List<UUID> userIds) {}

    public record BulkResendResult(int requested, int resent, int skipped) {}

    public record LocalEmailPreviewDto(
            UUID outboxId,
            String recipientEmail,
            String subject,
            DeliveryStatus deliveryStatus,
            String htmlBody,
            Instant createdAt
    ) {}

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<ActivationDashboardSummary>> summary() {
        Instant now = clock.instant();
        long total = userRepository.count();
        long active = userRepository.countByAccountStatus(AccountStatus.ACTIVE);
        long pending = userRepository.countByAccountStatus(AccountStatus.PENDING_ACTIVATION);

        List<UserEntity> pendingUsers = userRepository.findAll().stream()
                .filter(u -> u.getAccountStatus() == AccountStatus.PENDING_ACTIVATION)
                .toList();
        Map<UUID, AccountActivationTokenEntity> latestTokenByUser = loadLatestTokens(pendingUsers);

        long expired = pendingUsers.stream()
                .filter(u -> {
                    AccountActivationTokenEntity t = latestTokenByUser.get(u.getId());
                    return t == null || t.getConsumedAt() != null || !t.getExpiresAt().isAfter(now);
                })
                .count();

        long emailPending = outboxRepository.countByEventTypeAndDeliveryStatus(NotificationEventType.ACCOUNT_INVITATION, DeliveryStatus.PENDING)
                + outboxRepository.countByEventTypeAndDeliveryStatus(NotificationEventType.ACCOUNT_INVITATION, DeliveryStatus.RETRY_SCHEDULED);
        long emailDelivered = outboxRepository.countByEventTypeAndDeliveryStatus(NotificationEventType.ACCOUNT_INVITATION, DeliveryStatus.ACCEPTED)
                + outboxRepository.countByEventTypeAndDeliveryStatus(NotificationEventType.ACCOUNT_INVITATION, DeliveryStatus.DELIVERED);
        long emailFailed = outboxRepository.countByEventTypeAndDeliveryStatus(NotificationEventType.ACCOUNT_INVITATION, DeliveryStatus.FAILED);

        return ResponseEntity.ok(ApiResponse.ok(
                new ActivationDashboardSummary(total, active, pending, expired, emailPending, emailDelivered, emailFailed),
                now
        ));
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ActivationAccountRow>>> list(
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "100") int limit
    ) {
        Instant now = clock.instant();
        String normSearch = search == null ? "" : search.trim().toUpperCase();
        List<UserEntity> users = userRepository.findAll().stream()
                .filter(u -> normSearch.isEmpty() || u.getLoginIdentifier().toUpperCase().contains(normSearch))
                .toList();

        Map<UUID, AccountActivationTokenEntity> latestTokenByUser = loadLatestTokens(users);
        Map<UUID, NotificationOutboxEntity> latestOutboxByUser = loadLatestOutbox(users);

        List<ActivationAccountRow> rows = users.stream()
                .map(u -> {
                    AccountActivationTokenEntity token = latestTokenByUser.get(u.getId());
                    NotificationOutboxEntity outbox = latestOutboxByUser.get(u.getId());
                    boolean isExpired = u.getAccountStatus() == AccountStatus.PENDING_ACTIVATION
                            && (token == null || token.getConsumedAt() != null || !token.getExpiresAt().isAfter(now));
                    String role = u.getRoles().stream().findFirst().map(r -> r.getName().name()).orElse("USER");
                    return new ActivationAccountRow(
                            u.getId(),
                            u.getLoginIdentifier(),
                            u.getAccountStatus(),
                            role,
                            token != null ? token.getExpiresAt() : null,
                            isExpired,
                            outbox != null ? outbox.getDeliveryStatus() : null,
                            outbox != null ? outbox.getLastError() : null
                    );
                })
                .filter(r -> switch (status.toUpperCase()) {
                    case "PENDING" -> r.accountStatus() == AccountStatus.PENDING_ACTIVATION;
                    case "EXPIRED" -> r.invitationExpired();
                    case "ACTIVE" -> r.accountStatus() == AccountStatus.ACTIVE;
                    default -> true;
                })
                .limit(Math.max(1, Math.min(limit, 500)))
                .toList();

        return ResponseEntity.ok(ApiResponse.ok(rows, now));
    }

    @PostMapping("/{userId}/resend")
    public ResponseEntity<?> resendOne(
            @PathVariable UUID userId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        try {
            authService.adminResendActivation(userId, admin.getUsername());
            return ResponseEntity.ok(ApiResponse.ok(Map.of("message", "Activation invitation queued"), clock.instant()));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("RESEND_NOT_ALLOWED", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @PostMapping("/bulk-resend")
    public ResponseEntity<ApiResponse<BulkResendResult>> bulkResend(
            @Valid @RequestBody BulkResendRequest request,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        int resent = 0;
        int skipped = 0;
        for (UUID uid : request.userIds().stream().distinct().limit(2500).toList()) {
            try {
                authService.adminResendActivation(uid, admin.getUsername());
                resent++;
            } catch (RuntimeException ex) {
                skipped++;
            }
        }
        return ResponseEntity.ok(ApiResponse.ok(
                new BulkResendResult(request.userIds().size(), resent, skipped),
                clock.instant()
        ));
    }

    @PostMapping("/retry-failed")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Integer>>> retryFailed() {
        Instant now = clock.instant();
        List<NotificationOutboxEntity> failed = outboxRepository.findByEventTypeAndDeliveryStatusIn(
                NotificationEventType.ACCOUNT_INVITATION,
                List.of(DeliveryStatus.FAILED, DeliveryStatus.RETRY_SCHEDULED)
        );
        for (NotificationOutboxEntity o : failed) {
            o.requeueForRetry(now);
            outboxRepository.save(o);
        }
        return ResponseEntity.ok(ApiResponse.ok(Map.of("requeuedCount", failed.size()), now));
    }

    @GetMapping("/email-preview")
    @Transactional(readOnly = true)
    public ResponseEntity<?> emailPreview() {
        if (!exposeDevTokens) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiError.of("FEATURE_DISABLED",
                            "Local activation email preview is disabled in production.",
                            List.of(), clock.instant()));
        }
        List<NotificationOutboxEntity> invitations = outboxRepository
                .findTop50ByEventTypeOrderByCreatedAtDesc(NotificationEventType.ACCOUNT_INVITATION);
        List<LocalEmailPreviewDto> previews = invitations.stream()
                .map(o -> new LocalEmailPreviewDto(
                        o.getId(),
                        o.getRecipientContact(),
                        o.getSubject(),
                        o.getDeliveryStatus(),
                        extractHtmlPreview(o.getPayloadJson()),
                        o.getCreatedAt()
                ))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(previews, clock.instant()));
    }

    private String extractHtmlPreview(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            return "<p>No preview available.</p>";
        }
        try {
            Map<String, Object> map = objectMapper.readValue(payloadJson, new TypeReference<Map<String, Object>>() {});
            Object html = map.get("htmlBody");
            if (html != null) {
                return String.valueOf(html);
            }
            return "<p>Invitation delivered for <strong>" + map.getOrDefault("identifier", "")
                    + "</strong> (expires " + map.getOrDefault("expiresAtIst", "") + "). Sensitive link purged after delivery.</p>";
        } catch (Exception ex) {
            return "<p>Preview unavailable.</p>";
        }
    }

    private Map<UUID, AccountActivationTokenEntity> loadLatestTokens(List<UserEntity> users) {
        Map<UUID, AccountActivationTokenEntity> map = new HashMap<>();
        if (users.isEmpty()) return map;
        List<UUID> ids = users.stream().map(UserEntity::getId).toList();
        for (AccountActivationTokenEntity t : tokenRepository.findByUserIdIn(ids)) {
            UUID uid = t.getUser().getId();
            AccountActivationTokenEntity existing = map.get(uid);
            if (existing == null || (t.getCreatedAt() != null && existing.getCreatedAt() != null
                    && t.getCreatedAt().isAfter(existing.getCreatedAt()))) {
                map.put(uid, t);
            }
        }
        return map;
    }

    private Map<UUID, NotificationOutboxEntity> loadLatestOutbox(List<UserEntity> users) {
        Map<UUID, NotificationOutboxEntity> map = new HashMap<>();
        if (users.isEmpty()) return map;
        List<UUID> ids = users.stream().map(UserEntity::getId).toList();
        for (NotificationOutboxEntity o : outboxRepository.findByRecipientUserIdInAndEventTypeOrderByCreatedAtDesc(
                ids, NotificationEventType.ACCOUNT_INVITATION)) {
            map.putIfAbsent(o.getRecipientUserId(), o);
        }
        return map;
    }
}
