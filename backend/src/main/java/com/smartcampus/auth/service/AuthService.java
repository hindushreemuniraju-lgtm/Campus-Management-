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
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Core authentication, account activation, password change, and recovery service.
 */
@Service
public class AuthService {

    private static final Duration RESET_TTL = Duration.ofMinutes(30);

    @Value("${smartcampus.auth.activation-token-ttl-days:7}")
    private long activationTokenTtlDays;

    @Value("${smartcampus.auth.activation-resend-cooldown-seconds:60}")
    private long activationResendCooldownSeconds;

    private final UserJpaRepository userRepository;
    private final AccountActivationTokenJpaRepository activationTokenRepository;
    private final PasswordResetTokenJpaRepository resetTokenRepository;
    private final UserPreferenceJpaRepository preferenceRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthAuditService auditService;
    private final AcademicNotificationEventPublisher eventPublisher;
    private final Clock clock;
    private final TransactionTemplate txTemplate;
    private final TransactionTemplate readOnlyTxTemplate;

    public AuthService(
            UserJpaRepository userRepository,
            AccountActivationTokenJpaRepository activationTokenRepository,
            PasswordResetTokenJpaRepository resetTokenRepository,
            UserPreferenceJpaRepository preferenceRepository,
            PasswordEncoder passwordEncoder,
            AuthAuditService auditService,
            AcademicNotificationEventPublisher eventPublisher,
            Clock clock,
            PlatformTransactionManager transactionManager
    ) {
        this.userRepository = userRepository;
        this.activationTokenRepository = activationTokenRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.preferenceRepository = preferenceRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.txTemplate = new TransactionTemplate(transactionManager);
        this.readOnlyTxTemplate = new TransactionTemplate(transactionManager);
        this.readOnlyTxTemplate.setReadOnly(true);
    }

    @Transactional
    public String issueActivationToken(UserEntity user, String issuedByIdentifier) {
        String rawToken = TokenUtil.generateRawToken();
        Instant now = clock.instant();
        activationTokenRepository.invalidateActiveTokensForUser(user.getId(), now);
        Instant expiresAt = now.plus(Duration.ofDays(Math.max(1L, activationTokenTtlDays)));
        AccountActivationTokenEntity entity = new AccountActivationTokenEntity(
                UUID.randomUUID(),
                user,
                TokenUtil.sha256Hex(rawToken),
                expiresAt,
                now
        );
        activationTokenRepository.save(entity);
        eventPublisher.publishAccountInvitation(user, expiresAt, rawToken);
        auditService.record(issuedByIdentifier, user.getId(), "ACTIVATION_TOKEN_ISSUED", "SUCCESS", "One-time token generated");
        return rawToken;
    }

    /**
     * Self-service activation link renewal. Silently no-ops if user is missing,
     * already ACTIVE, DISABLED, or within resend cooldown to prevent account enumeration.
     */
    @Transactional
    public boolean resendActivationByIdentifier(String rawIdentifier) {
        String normalized = rawIdentifier.trim().toUpperCase();
        UserEntity user = userRepository.findByLoginIdentifier(normalized).orElse(null);
        if (user == null || user.getAccountStatus() != AccountStatus.PENDING_ACTIVATION) {
            auditService.record(normalized, user != null ? user.getId() : null,
                    "ACTIVATION_RESEND_SELF", "IGNORED", "Generic response returned");
            return false;
        }
        Instant now = clock.instant();
        AccountActivationTokenEntity latest = activationTokenRepository
                .findTopByUserIdOrderByCreatedAtDesc(user.getId()).orElse(null);
        if (latest != null && latest.getCreatedAt() != null
                && latest.getCreatedAt().plusSeconds(Math.max(0L, activationResendCooldownSeconds)).isAfter(now)) {
            auditService.record(normalized, user.getId(),
                    "ACTIVATION_RESEND_SELF", "COOLDOWN", "Resend cooldown active");
            return false;
        }
        issueActivationToken(user, normalized);
        return true;
    }

    @Transactional
    public String adminResendActivation(UUID userId, String adminIdentifier) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User account not found"));
        if (user.getAccountStatus() != AccountStatus.PENDING_ACTIVATION) {
            throw new IllegalStateException("Only PENDING_ACTIVATION accounts can receive activation invitations");
        }
        return issueActivationToken(user, adminIdentifier);
    }

    public void activateAccount(String rawIdentifier, String rawToken, String newPassword) {
        String normalizedId = rawIdentifier.trim().toUpperCase();
        String tokenHash = TokenUtil.sha256Hex(rawToken.trim());
        Instant validationNow = clock.instant();

        // Read & validate outside BCrypt so no DB connection is held during hashing
        // (uses txTemplate because findForConsumptionByTokenHash acquires a PESSIMISTIC_WRITE lock)
        UUID expectedUserId = txTemplate.execute(status -> {
            AccountActivationTokenEntity token = activationTokenRepository.findForConsumptionByTokenHash(tokenHash)
                    .orElseThrow(() -> new BadCredentialsException("Invalid or expired activation token"));
            UserEntity user = token.getUser();
            if (!user.getLoginIdentifier().equals(normalizedId) || !token.isUsable(validationNow)) {
                return null;
            }
            if (user.getAccountStatus() == AccountStatus.DISABLED) {
                throw new BadCredentialsException("Account is disabled");
            }
            if (user.getAccountStatus() == AccountStatus.ACTIVE) {
                throw new BadCredentialsException("Account is already activated");
            }
            return user.getId();
        });

        if (expectedUserId == null) {
            auditService.record(normalizedId, null, "ACCOUNT_ACTIVATION", "FAILURE", "Token invalid or expired");
            throw new BadCredentialsException("Invalid or expired activation token");
        }

        PasswordPolicyValidator.validateOrThrow(newPassword);
        String encodedPassword = passwordEncoder.encode(newPassword);

        txTemplate.executeWithoutResult(status -> {
            Instant commitNow = clock.instant();
            AccountActivationTokenEntity token = activationTokenRepository.findForConsumptionByTokenHash(tokenHash)
                    .orElseThrow(() -> new BadCredentialsException("Invalid or expired activation token"));
            UserEntity user = token.getUser();
            if (!user.getId().equals(expectedUserId)
                    || !user.getLoginIdentifier().equals(normalizedId)
                    || !token.isUsable(commitNow)) {
                auditService.record(normalizedId, user.getId(), "ACCOUNT_ACTIVATION", "FAILURE", "Token invalid or expired");
                throw new BadCredentialsException("Invalid or expired activation token");
            }
            if (user.getAccountStatus() == AccountStatus.DISABLED) {
                throw new BadCredentialsException("Account is disabled");
            }
            if (user.getAccountStatus() == AccountStatus.ACTIVE) {
                throw new BadCredentialsException("Account is already activated");
            }
            token.markConsumed(commitNow);
            user.activateWithPassword(encodedPassword, commitNow);
            activationTokenRepository.save(token);
            userRepository.save(user);
            auditService.record(normalizedId, user.getId(), "ACCOUNT_ACTIVATION", "SUCCESS", "Account activated");
        });
    }

    private record PasswordSnapshot(String loginIdentifier, String passwordHash) {}

    public void changePassword(UUID userId, String currentPassword, String newPassword) {
        PasswordSnapshot snapshot = readOnlyTxTemplate.execute(status -> {
            UserEntity user = userRepository.findById(userId)
                    .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
            return new PasswordSnapshot(user.getLoginIdentifier(), user.getPasswordHash());
        });

        // Perform BCrypt verification and encoding outside any DB transaction
        if (!passwordEncoder.matches(currentPassword, snapshot.passwordHash())) {
            auditService.record(snapshot.loginIdentifier(), userId, "PASSWORD_CHANGE", "FAILURE", "Current password mismatch");
            throw new BadCredentialsException("Current password is incorrect");
        }

        PasswordPolicyValidator.validateOrThrow(newPassword);
        String encodedNewPassword = passwordEncoder.encode(newPassword);

        txTemplate.executeWithoutResult(status -> {
            UserEntity user = userRepository.findById(userId)
                    .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
            if (user.getAccountStatus() == AccountStatus.DISABLED) {
                throw new BadCredentialsException("Account is disabled");
            }
            if (!Objects.equals(user.getPasswordHash(), snapshot.passwordHash())) {
                throw new BadCredentialsException("Credentials changed concurrently; please retry");
            }
            user.updatePassword(encodedNewPassword, clock.instant());
            userRepository.save(user);
            auditService.record(user.getLoginIdentifier(), userId, "PASSWORD_CHANGE", "SUCCESS", "Password updated");
        });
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
        eventPublisher.publishPasswordReset(user, expiresAt, rawToken);
        auditService.record(normalized, user.getId(), "PASSWORD_RESET_REQUEST", "SUCCESS", "Reset token issued via notification outbox");
        return rawToken;
    }

    public void completePasswordReset(String rawToken, String newPassword) {
        String tokenHash = TokenUtil.sha256Hex(rawToken.trim());
        Instant validationNow = clock.instant();

        UUID expectedUserId = txTemplate.execute(status -> {
            PasswordResetTokenEntity token = resetTokenRepository.findForConsumptionByTokenHash(tokenHash)
                    .orElseThrow(() -> new BadCredentialsException("Invalid or expired reset token"));
            if (!token.isUsable(validationNow)) {
                return null;
            }
            return token.getUser().getId();
        });

        if (expectedUserId == null) {
            auditService.record("PASSWORD_RESET", null, "PASSWORD_RESET_COMPLETE", "FAILURE", "Token expired or used");
            throw new BadCredentialsException("Invalid or expired reset token");
        }

        PasswordPolicyValidator.validateOrThrow(newPassword);
        String encodedPassword = passwordEncoder.encode(newPassword);

        txTemplate.executeWithoutResult(status -> {
            Instant commitNow = clock.instant();
            PasswordResetTokenEntity token = resetTokenRepository.findForConsumptionByTokenHash(tokenHash)
                    .orElseThrow(() -> new BadCredentialsException("Invalid or expired reset token"));
            UserEntity user = token.getUser();
            if (!user.getId().equals(expectedUserId) || !token.isUsable(commitNow)) {
                auditService.record(user.getLoginIdentifier(), user.getId(), "PASSWORD_RESET_COMPLETE", "FAILURE", "Token expired or used");
                throw new BadCredentialsException("Invalid or expired reset token");
            }
            token.markConsumed(commitNow);
            user.updatePassword(encodedPassword, commitNow);
            resetTokenRepository.save(token);
            userRepository.save(user);
            auditService.record(user.getLoginIdentifier(), user.getId(), "PASSWORD_RESET_COMPLETE", "SUCCESS", "Password reset completed");
        });
    }

    /**
     * Post-BCrypt revalidation + single-transaction login completion.
     * Re-checks account status and credential version (passwordChangedAt) to prevent
     * race conditions where an account is disabled or password is changed during BCrypt.
     * Uses a direct UPDATE for lastLoginAt to eliminate @Version optimistic locking contention.
     */
    @Transactional
    public UserSessionResponse completeLoginAndBuildSession(
            UUID userId,
            String identifier,
            Instant expectedPasswordChangedAt
    ) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Invalid login credentials"));
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            auditService.record(identifier, userId, "LOGIN", "FAILURE", "Account status is " + user.getAccountStatus());
            throw new BadCredentialsException("Account is not active");
        }
        if (!Objects.equals(user.getPasswordChangedAt(), expectedPasswordChangedAt)) {
            auditService.record(identifier, userId, "LOGIN", "FAILURE", "Credentials changed during authentication");
            throw new BadCredentialsException("Credentials are no longer valid");
        }

        Instant now = clock.instant();
        userRepository.updateLastLoginAt(userId, now);
        auditService.record(identifier, userId, "LOGIN", "SUCCESS", "Session established");

        UserPreferenceEntity prefs = preferenceRepository.findById(userId)
                .orElse(new UserPreferenceEntity(userId, "deep-teal", "light", now));
        return new UserSessionResponse(
                user.getId(),
                user.getLoginIdentifier(),
                user.getRoles().stream().map(r -> r.getName()).collect(Collectors.toUnmodifiableSet()),
                user.getAccountStatus(),
                user.isMustChangePassword(),
                user.getStudentId(),
                user.getTeacherId(),
                prefs.getPalette(),
                prefs.getThemeMode()
        );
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
