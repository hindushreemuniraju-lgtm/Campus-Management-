package com.smartcampus.auth.service;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.security.PasswordPolicyValidator;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provisions the initial administrator account ONLY when explicitly enabled
 * via environment variables (no hardcoded admin credentials).
 */
@Component
public class AdminBootstrapRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final boolean enabled;
    private final String adminIdentifier;
    private final String adminPassword;
    private final UserJpaRepository userRepository;
    private final RoleJpaRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthAuditService auditService;

    public AdminBootstrapRunner(
            @Value("${smartcampus.bootstrap.admin.enabled:false}") boolean enabled,
            @Value("${smartcampus.bootstrap.admin.identifier:}") String adminIdentifier,
            @Value("${smartcampus.bootstrap.admin.password:}") String adminPassword,
            UserJpaRepository userRepository,
            RoleJpaRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AuthAuditService auditService
    ) {
        this.enabled = enabled;
        this.adminIdentifier = adminIdentifier;
        this.adminPassword = adminPassword;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!enabled) {
            return;
        }
        if (adminIdentifier.isBlank() || adminPassword.isBlank()) {
            log.warn("Admin bootstrap enabled but identifier/password environment variables are empty; skipping.");
            return;
        }

        String normalized = adminIdentifier.trim().toUpperCase();
        if (userRepository.existsByLoginIdentifier(normalized)) {
            return;
        }

        PasswordPolicyValidator.validateOrThrow(adminPassword);
        RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN)
                .orElseThrow(() -> new IllegalStateException("ADMIN role missing"));

        UserEntity admin = new UserEntity(
                UUID.randomUUID(),
                normalized,
                passwordEncoder.encode(adminPassword),
                AccountStatus.ACTIVE,
                false,
                null,
                null,
                Set.of(adminRole)
        );
        userRepository.save(admin);
        auditService.record("SYSTEM_BOOTSTRAP", admin.getId(), "ADMIN_BOOTSTRAP", "SUCCESS", "Initial admin provisioned");
        log.info("Bootstrapped initial administrator account: {}", normalized);
    }
}
