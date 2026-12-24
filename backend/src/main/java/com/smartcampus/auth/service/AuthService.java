package com.smartcampus.auth.service;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.dto.AuthDtos.UserSessionResponse;
import com.smartcampus.auth.persistence.entity.AccountActivationTokenEntity;
import com.smartcampus.auth.persistence.entity.PasswordResetTokenEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.entity.UserPreferenceEntity;
import com.smartcampus.auth.persistence.repository.AccountActivationTokenJpaRepository;
import com.smartcampus.auth.persistence.repository.PasswordResetTokenJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.auth.persistence.repository.UserPreferenceJpaRepository;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.notification.service.AcademicNotificationEventPublisher;
import com.smartcampus.security.PasswordPolicyValidator;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.security.TokenUtil;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Core authentication, account activation, password change, and recovery service.
 */
@Service
public class AuthService {

    private static final Duration ACTIVATION_TTL = Duration.ofHours(24);
    private static final Duration RESET_TTL = Duration.ofMinutes(30);

    private final UserJpaRepository userRepository;
    private final AccountActivationTokenJpaRepository activationTokenRepository;
    private final PasswordResetTokenJpaRepository resetTokenRepository;
    private final UserPreferenceJpaRepository preferenceRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthAuditService auditService;
    private final AcademicNotificationEventPublisher eventPublisher;
    private final Clock clock;

    public AuthService(
            UserJpaRepository userRepository,
            AccountActivationTokenJpaRepository activationTokenRepository,
            PasswordResetTokenJpaRepository resetTokenRepository,
            UserPreferenceJpaRepository preferenceRepository,
            PasswordEncoder passwordEncoder,
            AuthAuditService auditService,
            AcademicNotificationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.activationTokenRepository = activationTokenRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.preferenceRepository = preferenceRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public String issueActivationToken(UserEntity user, String issuedByIdentifier) {
        String rawToken = TokenUtil.generateRawToken();
        Instant now = clock.instant();
        activationTokenRepository.invalidateActiveTokensForUser(user.getId(), now);
        Instant expiresAt = now.plus(ACTIVATION_TTL);
        AccountActivationTokenEntity entity = new AccountActivationTokenEntity(
                UUID.randomUUID(),
                user,
                TokenUtil.sha256Hex(rawToken),
                expiresAt,
                now
        );
        activationTokenRepository.save(entity);
        eventPublisher.publishAccountInvitation(user, expiresAt);
        auditService.record(issuedByIdentifier, user.getId(), "ACTIVATION_TOKEN_ISSUED", "SUCCESS", "One-time token generated");
        return rawToken;
    }

    @Transactional
    public void activateAccount(String rawIdentifier, String rawToken, String newPassword) {
        String normalizedId = rawIdentifier.trim().toUpperCase();
        String tokenHash = TokenUtil.sha256Hex(rawToken.trim());
        Instant now = clock.instant();

        AccountActivationTokenEntity token = activationTokenRepository.findForConsumptionByTokenHash(tokenHash)
                .orElseThrow(() -> new BadCredentialsException("Invalid or expired activation token"));

        UserEntity user = token.getUser();
        if (!user.getLoginIdentifier().equals(normalizedId) || !token.isUsable(now)) {
            auditService.record(normalizedId, user.getId(), "ACCOUNT_ACTIVATION", "FAILURE", "Token invalid or expired");
            throw new BadCredentialsException("Invalid or expired activation token");
        }
        if (user.getAccountStatus() == AccountStatus.DISABLED) {
            throw new BadCredentialsException("Account is disabled");
        }

        PasswordPolicyValidator.validateOrThrow(newPassword);
        token.markConsumed(now);
        user.activateWithPassword(passwordEncoder.encode(newPassword), now);
        activationTokenRepository.save(token);
        userRepository.save(user);

        auditService.record(normalizedId, user.getId(), "ACCOUNT_ACTIVATION", "SUCCESS", "Account activated");
    }

    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));

        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            auditService.record(user.getLoginIdentifier(), userId, "PASSWORD_CHANGE", "FAILURE", "Current password mismatch");
            throw new BadCredentialsException("Current password is incorrect");
        }

        PasswordPolicyValidator.validateOrThrow(newPassword);
        user.updatePassword(passwordEncoder.encode(newPassword), clock.instant());
        userRepository.save(user);
        auditService.record(user.getLoginIdentifier(), userId, "PASSWORD_CHANGE", "SUCCESS", "Password updated");
    }

    /**
     * Generates a password reset token for an active user.
     * Returns null when identifier is not found or disabled so callers always return
     * a generic response to prevent account enumeration.
     */
    @Transactional
    public String requestPasswordReset(String rawIdentifier) {
        String normalized = rawIdentifier.trim().toUpperCase();
        UserEntity user = userRepository.findByLoginIdentifier(normalized).orElse(null);
        if (user == null || user.getAccountStatus() != AccountStatus.ACTIVE) {
            auditService.record(normalized, null, "PASSWORD_RESET_REQUEST", "IGNORED", "Generic response returned");
            return null;
        }
        String rawToken = TokenUtil.generateRawToken();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(RESET_TTL);
        PasswordResetTokenEntity token = new PasswordResetTokenEntity(
                UUID.randomUUID(),
                user,
                TokenUtil.sha256Hex(rawToken),
                expiresAt,
                now
        );
        resetTokenRepository.save(token);
        eventPublisher.publishPasswordReset(user, expiresAt);
        auditService.record(normalized, user.getId(), "PASSWORD_RESET_REQUEST", "SUCCESS", "Reset token issued (mock delivery)");
        return rawToken;
    }

    @Transactional
    public void completePasswordReset(String rawToken, String newPassword) {
        String tokenHash = TokenUtil.sha256Hex(rawToken.trim());
        Instant now = clock.instant();
        PasswordResetTokenEntity token = resetTokenRepository.findForConsumptionByTokenHash(tokenHash)
                .orElseThrow(() -> new BadCredentialsException("Invalid or expired reset token"));

        if (!token.isUsable(now)) {
            auditService.record(token.getUser().getLoginIdentifier(), token.getUser().getId(), "PASSWORD_RESET_COMPLETE", "FAILURE", "Token expired or used");
            throw new BadCredentialsException("Invalid or expired reset token");
        }

        PasswordPolicyValidator.validateOrThrow(newPassword);
        token.markConsumed(now);
        UserEntity user = token.getUser();
        user.updatePassword(passwordEncoder.encode(newPassword), now);
        resetTokenRepository.save(token);
        userRepository.save(user);
        auditService.record(user.getLoginIdentifier(), user.getId(), "PASSWORD_RESET_COMPLETE", "SUCCESS", "Password reset completed");
    }

    @Transactional
    public void recordSuccessfulLogin(UUID userId, String identifier) {
        userRepository.findById(userId).ifPresent(user -> {
            user.recordLogin(clock.instant());
            userRepository.save(user);
        });
        auditService.record(identifier, userId, "LOGIN", "SUCCESS", "Session established");
    }

    @Transactional(readOnly = true)
    public UserSessionResponse buildSessionResponse(SmartCampusUserDetails principal) {
        UserPreferenceEntity prefs = preferenceRepository.findById(principal.getUserId())
                .orElse(new UserPreferenceEntity(principal.getUserId(), "deep-teal", "light", clock.instant()));
        return new UserSessionResponse(
                principal.getUserId(),
                principal.getUsername(),
                principal.getRoles().stream().collect(Collectors.toUnmodifiableSet()),
                principal.getAccountStatus(),
                principal.isMustChangePassword(),
                principal.getStudentId(),
                principal.getTeacherId(),
                prefs.getPalette(),
                prefs.getThemeMode()
        );
    }

    public UserRole primaryRole(SmartCampusUserDetails principal) {
        return principal.getRoles().iterator().next();
    }
}
