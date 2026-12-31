package com.smartcampus.auth.controller;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.dto.AuthDtos.ActivateAccountRequest;
import com.smartcampus.auth.dto.AuthDtos.ChangePasswordRequest;
import com.smartcampus.auth.dto.AuthDtos.ForgotPasswordRequest;
import com.smartcampus.auth.dto.AuthDtos.LoginRequest;
import com.smartcampus.auth.dto.AuthDtos.MessageResponse;
import com.smartcampus.auth.dto.AuthDtos.ResetPasswordRequest;
import com.smartcampus.auth.dto.AuthDtos.UserSessionResponse;
import com.smartcampus.auth.service.AuthService;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.AbsoluteSessionLifetimeFilter;
import com.smartcampus.security.LoginRateLimiter;
import com.smartcampus.security.SmartCampusUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for server-side session authentication, activation, and password management.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final AuthService authService;
    private final AuthAuditService auditService;
    private final LoginRateLimiter rateLimiter;
    private final SecurityContextRepository securityContextRepository;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final CsrfTokenRepository csrfTokenRepository;
    private final Clock clock;
    private final Semaphore authConcurrencySemaphore;
    private final long authAcquireTimeoutMs;

    @Value("${smartcampus.session.absolute-max-lifetime-minutes:480}")
    private long absoluteMaxLifetimeMinutes;

    @Value("${smartcampus.session.warning-before-expiry-seconds:300}")
    private long warningBeforeExpirySeconds;

    public AuthController(
            AuthenticationManager authenticationManager,
            AuthService authService,
            AuthAuditService auditService,
            LoginRateLimiter rateLimiter,
            SecurityContextRepository securityContextRepository,
            SessionAuthenticationStrategy sessionAuthenticationStrategy,
            CsrfTokenRepository csrfTokenRepository,
            Clock clock,
            @Value("${smartcampus.security.auth-concurrency-limit:12}") int authConcurrencyLimit,
            @Value("${smartcampus.security.auth-acquire-timeout-ms:20000}") long authAcquireTimeoutMs
    ) {
        this.authenticationManager = authenticationManager;
        this.authService = authService;
        this.auditService = auditService;
        this.rateLimiter = rateLimiter;
        this.securityContextRepository = securityContextRepository;
        this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
        this.csrfTokenRepository = csrfTokenRepository;
        this.clock = clock;
        this.authConcurrencySemaphore = new Semaphore(Math.max(1, authConcurrencyLimit), true);
        this.authAcquireTimeoutMs = Math.max(100L, authAcquireTimeoutMs);
    }

    public record CsrfResponse(String token) {}

    public record SessionStatusResponse(
            boolean active,
            int idleTimeoutSeconds,
            Instant absoluteExpiresAt,
            long secondsRemaining,
            long warningThresholdSeconds
    ) {}

    @GetMapping("/csrf")
    public ResponseEntity<ApiResponse<CsrfResponse>> csrf(CsrfToken token) {
        return ResponseEntity.ok(ApiResponse.ok(new CsrfResponse(token.getToken()), clock.instant()));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String normalizedId = request.identifier().trim().toUpperCase();
        String clientIp = httpRequest.getRemoteAddr();

        if (!rateLimiter.allowAttempt("login:ip:" + clientIp)
                || !rateLimiter.allowAttempt("login:id:" + normalizedId)) {
            auditService.record(normalizedId, null, "LOGIN", "RATE_LIMITED", "Too many login attempts");
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiError.of("RATE_LIMITED", "Too many login attempts. Please wait and try again.", List.of(), clock.instant()));
        }

        boolean acquired;
        try {
            acquired = authConcurrencySemaphore.tryAcquire(authAcquireTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("Retry-After", "2")
                    .body(ApiError.of("AUTH_BUSY", "Authentication interrupted. Please retry.", List.of(), clock.instant()));
        }
        if (!acquired) {
            auditService.record(normalizedId, null, "LOGIN", "OVERLOAD", "Bounded auth concurrency limit reached");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .header("Retry-After", "2")
                    .body(ApiError.of("AUTH_BUSY", "Authentication service is busy. Please retry shortly.", List.of(), clock.instant()));
        }

        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedId, request.password())
            );
            SmartCampusUserDetails principal = (SmartCampusUserDetails) auth.getPrincipal();
            UserSessionResponse sessionResponse = authService.completeLoginAndBuildSession(
                    principal.getUserId(),
                    normalizedId,
                    principal.getPasswordChangedAt()
            );

            httpRequest.getSession(true);
            sessionAuthenticationStrategy.onAuthentication(auth, httpRequest, httpResponse);
            // Force eager CSRF cookie emission after CsrfAuthenticationStrategy rotates/clears the token
            CsrfToken rotatedCsrf = (CsrfToken) httpRequest.getAttribute(CsrfToken.class.getName());
            if (rotatedCsrf != null) {
                rotatedCsrf.getToken();
            }

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, httpRequest, httpResponse);

            HttpSession currentSession = httpRequest.getSession(false);
            if (currentSession != null) {
                Instant loginNow = clock.instant();
                currentSession.setAttribute(
                        AbsoluteSessionLifetimeFilter.SESSION_CREATED_AT_ATTR,
                        loginNow
                );
                currentSession.setAttribute(
                        AbsoluteSessionLifetimeFilter.LAST_USER_ACTIVITY_ATTR,
                        loginNow
                );
            }

            rateLimiter.reset("login:id:" + normalizedId);
            return ResponseEntity.ok(ApiResponse.ok(sessionResponse, clock.instant()));
        } catch (AuthenticationException ex) {
            auditService.record(normalizedId, null, "LOGIN", "FAILURE", "Invalid credentials or inactive account");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiError.of("INVALID_CREDENTIALS", "Invalid login credentials", List.of(), clock.instant()));
        } finally {
            authConcurrencySemaphore.release();
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<MessageResponse>> logout(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        if (principal != null) {
            auditService.record(principal.getUsername(), principal.getUserId(), "LOGOUT", "SUCCESS", "Session invalidated");
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        csrfTokenRepository.saveToken(null, request, response);
        return ResponseEntity.ok(ApiResponse.ok(new MessageResponse("Logged out successfully"), clock.instant()));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserSessionResponse>> me(
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(authService.buildSessionResponse(principal), clock.instant()));
    }

    @GetMapping("/session-status")
    public ResponseEntity<ApiResponse<SessionStatusResponse>> sessionStatus(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Instant now = clock.instant();
        if (session == null) {
            return ResponseEntity.ok(ApiResponse.ok(
                    new SessionStatusResponse(false, 0, now, 0, warningBeforeExpirySeconds),
                    now
            ));
        }
        int idleTimeout = session.getMaxInactiveInterval();
        Instant createdAt = session.getAttribute(AbsoluteSessionLifetimeFilter.SESSION_CREATED_AT_ATTR) instanceof Instant inst
                ? inst
                : Instant.ofEpochMilli(session.getCreationTime());
        Instant absoluteExpiresAt = createdAt.plus(Duration.ofMinutes(Math.max(5, absoluteMaxLifetimeMinutes)));
        Instant lastActivity = session.getAttribute(AbsoluteSessionLifetimeFilter.LAST_USER_ACTIVITY_ATTR) instanceof Instant act
                ? act
                : Instant.ofEpochMilli(session.getLastAccessedTime());
        Instant idleExpiresAt = lastActivity.plusSeconds(Math.max(60, idleTimeout));
        Instant effectiveExpiry = absoluteExpiresAt.isBefore(idleExpiresAt) ? absoluteExpiresAt : idleExpiresAt;
        long remaining = Math.max(0, Duration.between(now, effectiveExpiry).getSeconds());
        return ResponseEntity.ok(ApiResponse.ok(
                new SessionStatusResponse(true, idleTimeout, absoluteExpiresAt, remaining, warningBeforeExpirySeconds),
                now
        ));
    }

    public record ResendActivationRequest(@jakarta.validation.constraints.NotBlank String identifier) {}

    @PostMapping("/activate")
    public ResponseEntity<?> activate(
            @Valid @RequestBody ActivateAccountRequest request,
            HttpServletRequest httpRequest
    ) {
        String key = "activate:ip:" + httpRequest.getRemoteAddr();
        if (!rateLimiter.allowAttempt(key)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiError.of("RATE_LIMITED", "Too many activation attempts. Please wait.", List.of(), clock.instant()));
        }
        try {
            authService.activateAccount(request.identifier(), request.token(), request.newPassword());
            return ResponseEntity.ok(ApiResponse.ok(
                    new MessageResponse("Account activated successfully. You may now sign in."),
                    clock.instant()
            ));
        } catch (AuthenticationException | IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiError.of("ACTIVATION_FAILED", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @PostMapping("/activation/resend")
    public ResponseEntity<?> resendActivation(
            @Valid @RequestBody ResendActivationRequest request,
            HttpServletRequest httpRequest
    ) {
        String normalized = request.identifier().trim().toUpperCase();
        if (!rateLimiter.allowAttempt("resend:ip:" + httpRequest.getRemoteAddr())
                || !rateLimiter.allowAttempt("resend:id:" + normalized)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiError.of("RATE_LIMITED", "Too many resend requests. Please wait and try again.", List.of(), clock.instant()));
        }
        authService.resendActivationByIdentifier(normalized);
        return ResponseEntity.ok(ApiResponse.ok(
                new MessageResponse("If an eligible pending account exists for that ID, a new activation link has been queued for its registered institutional email."),
                clock.instant()
        ));
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        try {
            authService.changePassword(principal.getUserId(), request.currentPassword(), request.newPassword());
            HttpSession session = httpRequest.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            SecurityContextHolder.clearContext();
            csrfTokenRepository.saveToken(null, httpRequest, httpResponse);
            return ResponseEntity.ok(ApiResponse.ok(
                    new MessageResponse("Password changed successfully. Please sign in again."),
                    clock.instant()
            ));
        } catch (AuthenticationException | IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiError.of("PASSWORD_CHANGE_FAILED", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        if (!rateLimiter.allowAttempt("reset:ip:" + httpRequest.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiError.of("RATE_LIMITED", "Too many recovery requests. Please wait.", List.of(), clock.instant()));
        }
        authService.requestPasswordReset(request.identifier());
        return ResponseEntity.ok(ApiResponse.ok(
                new MessageResponse("If the account is eligible for recovery, instructions have been queued via the configured institutional channel."),
                clock.instant()
        ));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        try {
            authService.completePasswordReset(request.token(), request.newPassword());
            return ResponseEntity.ok(ApiResponse.ok(
                    new MessageResponse("Password has been reset. You may now sign in."),
                    clock.instant()
            ));
        } catch (AuthenticationException | IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiError.of("RESET_FAILED", ex.getMessage(), List.of(), clock.instant()));
        }
    }
}
