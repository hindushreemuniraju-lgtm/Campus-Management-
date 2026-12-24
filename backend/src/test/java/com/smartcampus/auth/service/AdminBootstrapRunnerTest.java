package com.smartcampus.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.UserRole;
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
    @Mock private AuthAuditService auditService;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Test
    void createsAdminWhenEnabledAndCredentialsProvided() {
        RoleEntity adminRole = new RoleEntity(UUID.randomUUID(), UserRole.ADMIN);
        when(userRepository.existsByLoginIdentifier("ADMIN01")).thenReturn(false);
        when(roleRepository.findByName(UserRole.ADMIN)).thenReturn(Optional.of(adminRole));

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                true, " admin01 ", "StrongDevAdminPass!",
                userRepository, roleRepository, passwordEncoder, auditService
        );
        runner.run();

        ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getLoginIdentifier()).isEqualTo("ADMIN01");
        assertThat(passwordEncoder.matches("StrongDevAdminPass!", captor.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void skipsSafelyWhenCredentialsAreBlank() {
        AdminBootstrapRunner runner = new AdminBootstrapRunner(
                true, "", "",
                userRepository, roleRepository, passwordEncoder, auditService
        );
        runner.run();

        verify(userRepository, never()).save(any());
    }
}
