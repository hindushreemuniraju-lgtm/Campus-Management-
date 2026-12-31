package com.smartcampus.auth.service;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.SystemBootstrapStateEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.SystemBootstrapStateJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.security.PasswordPolicyValidator;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-time initial Primary Administrator bootstrap runner.
 * <p>
 * Security guarantees:
 * <ul>
 *   <li>Runs ONLY when {@code SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED=true}.</li>
 *   <li>Reads credentials solely from secured environment configuration (no hardcoded passwords).</li>
 *   <li>Never logs passwords, password hashes, or tokens.</li>
 *   <li>Permanently locks itself once initialized (tracked in {@code system_bootstrap_state}
 *       and verified against existing admin accounts) so bootstrap credentials cannot be reused.</li>
 *   <li>In production, forces password change on first login by default.</li>
 * </ul>
 */
@Component
public class AdminBootstrapRunner implements CommandLineRunner {

    public static final String PRIMARY_ADMIN_BOOTSTRAP_KEY = "PRIMARY_ADMIN_INITIALIZED";

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final boolean enabled;
    private final String adminIdentifier;
    private final String adminPassword;
    private final String adminEmail;
    private final boolean requirePasswordChange;
    private final UserJpaRepository userRepository;
    private final RoleJpaRepository roleRepository;
    private final SystemBootstrapStateJpaRepository bootstrapStateRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthAuditService auditService;
    private final Clock clock;

    @Autowired
    public AdminBootstrapRunner(
            @Value("${smartcampus.bootstrap.admin.enabled:false}") boolean enabled,
            @Value("${smartcampus.bootstrap.admin.identifier:}") String adminIdentifier,
            @Value("${smartcampus.bootstrap.admin.password:}") String adminPassword,
            @Value("${smartcampus.bootstrap.admin.email:}") String adminEmail,
            @Value("${smartcampus.bootstrap.admin.require-password-change:false}") boolean requirePasswordChange,
            UserJpaRepository userRepository,
            RoleJpaRepository roleRepository,
            SystemBootstrapStateJpaRepository bootstrapStateRepository,
            PasswordEncoder passwordEncoder,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.enabled = enabled;
        this.adminIdentifier = adminIdentifier != null ? adminIdentifier : "";
        this.adminPassword = adminPassword != null ? adminPassword : "";
        this.adminEmail = adminEmail != null ? adminEmail : "";
        this.requirePasswordChange = requirePasswordChange;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.bootstrapStateRepository = bootstrapStateRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!enabled) {
            return;
        }

        if (bootstrapStateRepository.existsById(PRIMARY_ADMIN_BOOTSTRAP_KEY)
                || userRepository.countDistinctAdminAccounts() > 0) {
            log.info("Primary administrator bootstrap is already permanently locked; skipping.");
            return;
        }

        if (adminIdentifier.isBlank() || adminPassword.isBlank()) {
            log.warn("Admin bootstrap enabled but required environment variables are empty; skipping.");
            return;
        }

        String normalized = adminIdentifier.trim().toUpperCase();
        if (userRepository.existsByLoginIdentifier(normalized)) {
            log.warn("Bootstrap identifier already belongs to an existing account; refusing overwrite.");
            return;
        }

        PasswordPolicyValidator.validateOrThrow(adminPassword);
        String validatedEmail = null;
        if (!adminEmail.isBlank()) {
            validatedEmail = new EmailAddress(adminEmail.trim()).value();
        }

        RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN)
                .orElseThrow(() -> new IllegalStateException("ADMIN role missing"));
        RoleEntity primaryAdminRole = roleRepository.findByName(UserRole.PRIMARY_ADMIN)
                .orElseThrow(() -> new IllegalStateException("PRIMARY_ADMIN role missing"));

        UserEntity admin = new UserEntity(
                UUID.randomUUID(),
                normalized,
                passwordEncoder.encode(adminPassword),
                AccountStatus.ACTIVE,
                requirePasswordChange,
                null,
                null,
                Set.of(adminRole, primaryAdminRole)
        );
        if (validatedEmail != null) {
            admin.setEmail(validatedEmail);
        }
        userRepository.save(admin);

        bootstrapStateRepository.save(new SystemBootstrapStateEntity(
                PRIMARY_ADMIN_BOOTSTRAP_KEY,
                clock.instant(),
                "SYSTEM_BOOTSTRAP"
        ));

        auditService.record(
                "SYSTEM_BOOTSTRAP",
                admin.getId(),
                "PRIMARY_ADMIN_BOOTSTRAP",
                "SUCCESS",
                "Initial PRIMARY_ADMIN provisioned; mustChangePassword=" + requirePasswordChange
        );
        log.info("Initial PRIMARY_ADMIN account provisioned and bootstrap permanently locked (mustChangePassword={}).",
                requirePasswordChange);
    }
}
