package com.smartcampus.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.SystemBootstrapStateEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.SystemBootstrapStateJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

    @Mock private UserJpaRepository userRepository;
    @Mock private RoleJpaRepository roleRepository;
    @Mock private SystemBootstrapStateJpaRepository bootstrapStateRepository;
    @Mock private AuthAuditService auditService;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-31T03:00:00Z"), ZoneOffset.UTC);

    @Test
    void createsPrimaryAdminAndLocksBootstrapWhenUninitialized() {
        RoleEntity adminRole = new RoleEntity(UUID.randomUUID(), UserRole.ADMIN);
        RoleEntity primaryAdminRole = new RoleEntity(UUID.randomUUID(), UserRole.PRIMARY_ADMIN);
        when(bootstrapStateRepository.existsById(AdminBootstrapRunner.PRIMARY_ADMIN_BOOTSTRAP_KEY)).thenReturn(false);
        when(userRepository.countDistinctAdminAccounts()).thenReturn(0L);
        when(userRepository.existsByLoginIdentifier("ADMIN01")).thenReturn(false);
        when(roleRepository.findByName(UserRole.ADMIN)).thenReturn(Optional.of(adminRole));
        when(roleRepository.findByName(UserRole.PRIMARY_ADMIN)).thenReturn(Optional.of(primaryAdminRole));

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                true, " admin01 ", "StrongDevAdminPass!", "principal@college.edu", true,
                userRepository, roleRepository, bootstrapStateRepository, passwordEncoder, auditService, clock
        );
        runner.run();

        ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(userCaptor.capture());
        UserEntity saved = userCaptor.getValue();
        assertThat(saved.getLoginIdentifier()).isEqualTo("ADMIN01");
        assertThat(saved.getEmail()).isEqualTo("principal@college.edu");
        assertThat(saved.isMustChangePassword()).isTrue();
        assertThat(saved.hasRole(UserRole.ADMIN)).isTrue();
        assertThat(saved.hasRole(UserRole.PRIMARY_ADMIN)).isTrue();
        assertThat(passwordEncoder.matches("StrongDevAdminPass!", saved.getPasswordHash())).isTrue();

        ArgumentCaptor<SystemBootstrapStateEntity> lockCaptor = ArgumentCaptor.forClass(SystemBootstrapStateEntity.class);
        verify(bootstrapStateRepository).save(lockCaptor.capture());
        assertThat(lockCaptor.getValue().getBootstrapKey()).isEqualTo(AdminBootstrapRunner.PRIMARY_ADMIN_BOOTSTRAP_KEY);
    }

    @Test
    void refusesReuseOnceBootstrapStateIsLocked() {
        when(bootstrapStateRepository.existsById(AdminBootstrapRunner.PRIMARY_ADMIN_BOOTSTRAP_KEY)).thenReturn(true);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                true, "ADMIN99", "AnotherStrongPass!", "", true,
                userRepository, roleRepository, bootstrapStateRepository, passwordEncoder, auditService, clock
        );
        runner.run();

        verify(userRepository, never()).save(any());
        verify(bootstrapStateRepository, never()).save(any());
    }

    @Test
    void skipsSafelyWhenAdminAlreadyExistsEvenWithoutLockRow() {
        when(bootstrapStateRepository.existsById(AdminBootstrapRunner.PRIMARY_ADMIN_BOOTSTRAP_KEY)).thenReturn(false);
        when(userRepository.countDistinctAdminAccounts()).thenReturn(1L);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                true, "ADMIN99", "AnotherStrongPass!", "", true,
                userRepository, roleRepository, bootstrapStateRepository, passwordEncoder, auditService, clock
        );
        runner.run();

        verify(userRepository, never()).save(any());
    }

    @Test
    void skipsSafelyWhenCredentialsAreBlank() {
        when(bootstrapStateRepository.existsById(AdminBootstrapRunner.PRIMARY_ADMIN_BOOTSTRAP_KEY)).thenReturn(false);
        when(userRepository.countDistinctAdminAccounts()).thenReturn(0L);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                true, "", "", "", false,
                userRepository, roleRepository, bootstrapStateRepository, passwordEncoder, auditService, clock
        );
        runner.run();

        verify(userRepository, never()).save(any());
    }
}
