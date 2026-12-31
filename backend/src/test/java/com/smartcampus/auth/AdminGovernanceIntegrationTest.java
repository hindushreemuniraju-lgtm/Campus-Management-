package com.smartcampus.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.SystemBootstrapStateJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.auth.service.AdminBootstrapRunner;
import com.smartcampus.auth.service.AuthService;
import com.smartcampus.common.domain.UserRole;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end verification of clean production DB initialization (V1-V18),
 * one-time PRIMARY_ADMIN bootstrap lock, max-2 administrator governance,
 * dev-token suppression when smartcampus.security.expose-dev-tokens=false,
 * and first-time college setup checklist APIs.
 */
@SpringBootTest(properties = {
        "smartcampus.security.expose-dev-tokens=false",
        "smartcampus.bootstrap.admin.enabled=true",
        "smartcampus.bootstrap.admin.identifier=MAINADMIN",
        "smartcampus.bootstrap.admin.password=ProdInitStrongPass!2026",
        "smartcampus.bootstrap.admin.email=principal@smartcampus.test",
        "smartcampus.bootstrap.admin.require-password-change=true",
        "smartcampus.notifications.outbox.worker-enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AdminGovernanceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private SystemBootstrapStateJpaRepository bootstrapStateRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthAuditService auditService;
    @Autowired private AuthService authService;
    @Autowired private Clock clock;

    @Test
    void cleanDbInitBootstrapGovernanceAndSetupEndToEnd() throws Exception {
        // 1. Verify clean production DB contains ZERO demo academic or operational records
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles", Integer.class)).isEqualTo(4);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM students", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM teachers", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM subjects", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_versions", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM attendance_sessions", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM attendance_records", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM assessments", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM assessment_marks", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_aliases", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM timetable_import_jobs", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM account_activation_tokens", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notification_outbox", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM institution_profile", Integer.class)).isZero();

        // 2. Verify initial PRIMARY_ADMIN was bootstrapped once with forced password change & lock row
        assertThat(userRepository.countDistinctAdminAccounts()).isEqualTo(1);
        assertThat(bootstrapStateRepository.existsById(AdminBootstrapRunner.PRIMARY_ADMIN_BOOTSTRAP_KEY)).isTrue();
        UserEntity primary = userRepository.findByLoginIdentifier("MAINADMIN").orElseThrow();
        assertThat(primary.hasRole(UserRole.ADMIN)).isTrue();
        assertThat(primary.hasRole(UserRole.PRIMARY_ADMIN)).isTrue();
        assertThat(primary.isMustChangePassword()).isTrue();
        assertThat(primary.getEmail()).isEqualTo("principal@smartcampus.test");

        // 3. Re-running bootstrap with different credentials must be permanently blocked
        AdminBootstrapRunner secondAttempt = new AdminBootstrapRunner(
                true, "INTRUDER01", "AnotherStrongPass!99", "x@y.test", true,
                userRepository, roleRepository, bootstrapStateRepository, passwordEncoder, auditService, clock
        );
        secondAttempt.run();
        assertThat(userRepository.existsByLoginIdentifier("INTRUDER01")).isFalse();
        assertThat(userRepository.countDistinctAdminAccounts()).isEqualTo(1);

        // 4. Verify no public administrator signup endpoint exists
        mockMvc.perform(post("/api/v1/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"ROGUE\",\"password\":\"StrongPass!2026\"}"))
                .andExpect(status().isUnauthorized());

        // 5. Log in as PRIMARY_ADMIN, verify mustChangePassword, change password, re-login
        MockHttpSession initialSession = login("MAINADMIN", "ProdInitStrongPass!2026");
        mockMvc.perform(get("/api/v1/auth/me").session(initialSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));

        mockMvc.perform(post("/api/v1/auth/change-password").session(initialSession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"ProdInitStrongPass!2026\",\"newPassword\":\"PrimaryChanged!2026\"}"))
                .andExpect(status().isOk());

        MockHttpSession primarySession = login("MAINADMIN", "PrimaryChanged!2026");
        mockMvc.perform(get("/api/v1/auth/me").session(primarySession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(false));

        // 6. Local email preview must be disabled (expose-dev-tokens=false)
        mockMvc.perform(get("/api/v1/admin/accounts/activations/email-preview").session(primarySession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FEATURE_DISABLED"));

        // 7. Create secondary ADMIN (ADMIN02) — raw activation token MUST be hidden (null)
        MvcResult createRes = mockMvc.perform(post("/api/v1/admin/accounts/admins").session(primarySession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"ADMIN02\",\"email\":\"office@smartcampus.test\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.loginIdentifier").value("ADMIN02"))
                .andExpect(jsonPath("$.data.accountStatus").value("PENDING_ACTIVATION"))
                .andExpect(jsonPath("$.data.devActivationToken").doesNotExist())
                .andReturn();
        UUID secondaryId = UUID.fromString(
                objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("userId").asText()
        );
        UserEntity secondary = userRepository.findById(secondaryId).orElseThrow();
        assertThat(secondary.hasRole(UserRole.ADMIN)).isTrue();
        assertThat(secondary.hasRole(UserRole.PRIMARY_ADMIN)).isFalse();

        // 8. Creating a 3rd admin must be blocked (409 ADMIN_LIMIT_REACHED)
        mockMvc.perform(post("/api/v1/admin/accounts/admins").session(primarySession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"ADMIN03\",\"email\":\"third@smartcampus.test\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ADMIN_LIMIT_REACHED"));

        // 9. Last active PRIMARY_ADMIN cannot be disabled
        mockMvc.perform(patch("/api/v1/admin/accounts/" + primary.getId() + "/status")
                        .session(primarySession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_PRIMARY_ADMIN_PROTECTED"));

        // 10. Activate ADMIN02 via AuthService token (simulating email link) and verify RBAC restrictions
        String rawActivation = authService.issueActivationToken(secondary, "MAINADMIN");
        authService.activateAccount("ADMIN02", rawActivation, "SecondaryPass!2026");

        MockHttpSession secondarySession = login("ADMIN02", "SecondaryPass!2026");

        // Secondary admin sees read-only roster
        mockMvc.perform(get("/api/v1/admin/accounts/admins").session(secondarySession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentCount").value(2))
                .andExpect(jsonPath("$.data.callerIsPrimaryAdmin").value(false));

        // Secondary admin is BLOCKED from creating, modifying, disabling, or recovering admin accounts
        mockMvc.perform(post("/api/v1/admin/accounts/admins").session(secondarySession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"ADMIN03\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/admin/accounts/" + primary.getId() + "/status")
                        .session(secondarySession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/accounts/" + primary.getId() + "/activation-token")
                        .session(secondarySession).with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/accounts/admins/" + secondaryId + "/recovery")
                        .session(secondarySession).with(csrf()))
                .andExpect(status().isForbidden());

        // 11. PRIMARY_ADMIN can disable and re-enable secondary admin
        mockMvc.perform(patch("/api/v1/admin/accounts/" + secondaryId + "/status")
                        .session(primarySession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("DISABLED"));

        mockMvc.perform(patch("/api/v1/admin/accounts/" + secondaryId + "/status")
                        .session(primarySession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountStatus").value("ACTIVE"));

        // 12. First-time college setup checklist & institution profile
        mockMvc.perform(get("/api/v1/admin/setup/status").session(primarySession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.institutionConfigured").value(false))
                .andExpect(jsonPath("$.data.primaryAdminConfigured").value(true))
                .andExpect(jsonPath("$.data.adminCount").value(2));

        mockMvc.perform(put("/api/v1/admin/setup/institution-profile")
                        .session(primarySession).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "institutionName": "SmartCampus Institute of Technology",
                                  "institutionCode": "SCIT",
                                  "address": "Bengaluru",
                                  "contactEmail": "office@scit.edu",
                                  "campusTimezone": "Asia/Kolkata"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.institutionCode").value("SCIT"));

        mockMvc.perform(get("/api/v1/admin/setup/status").session(primarySession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.institutionConfigured").value(true));

        // 13. Confirm audit logs recorded governance events without leaking secrets
        String auditJson = mockMvc.perform(get("/api/v1/admin/audit-logs?page=0&size=50").session(primarySession))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(auditJson)
                .contains("PRIMARY_ADMIN_BOOTSTRAP")
                .contains("SECONDARY_ADMIN_CREATED")
                .contains("LAST_PRIMARY_ADMIN_PROTECTION")
                .contains("INSTITUTION_PROFILE_UPDATED")
                .doesNotContain("ProdInitStrongPass!2026")
                .doesNotContain("PrimaryChanged!2026")
                .doesNotContain(rawActivation);

        JsonNode logs = objectMapper.readTree(auditJson).path("data").path("content");
        assertThat(logs.isArray()).isTrue();
        assertThat(logs.size()).isGreaterThanOrEqualTo(5);
    }

    private MockHttpSession login(String identifier, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }
}
