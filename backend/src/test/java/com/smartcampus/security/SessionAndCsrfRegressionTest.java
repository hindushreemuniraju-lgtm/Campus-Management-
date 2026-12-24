package com.smartcampus.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.UserRole;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class SessionAndCsrfRegressionTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private RoleJpaRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private void ensureUser(String identifier, UserRole role, String rawPassword) {
        if (userRepository.findByLoginIdentifier(identifier).isPresent()) {
            return;
        }
        RoleEntity roleEntity = roleRepository.findByName(role).orElseThrow();
        UserEntity user = new UserEntity(
                UUID.randomUUID(),
                identifier,
                passwordEncoder.encode(rawPassword),
                AccountStatus.ACTIVE,
                false,
                null,
                null,
                Set.of(roleEntity)
        );
        userRepository.save(user);
    }

    @Test
    void loginRotatesSessionAndCsrfTokenSupportsRepeatedNavigationAndLogoutInvalidates() throws Exception {
        ensureUser("SECADMIN01", UserRole.ADMIN, "SecAdmin#2026!");

        // 1. Pre-login CSRF token and initial session
        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie initialXsrf = csrfRes.getResponse().getCookie("XSRF-TOKEN");
        assertThat(initialXsrf).isNotNull();

        MockHttpSession preLoginSession = new MockHttpSession();
        String preLoginSessionId = preLoginSession.getId();

        // 2. Login rotates session ID (session fixation protection) and rotates CSRF token
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .session(preLoginSession)
                        .cookie(initialXsrf)
                        .header("X-XSRF-TOKEN", initialXsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"SECADMIN01\",\"password\":\"SecAdmin#2026!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.loginIdentifier").value("SECADMIN01"))
                .andReturn();

        MockHttpSession authSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertThat(authSession).isNotNull();
        assertThat(authSession.getId()).isNotEqualTo(preLoginSessionId);

        Cookie rotatedXsrf = java.util.Arrays.stream(loginRes.getResponse().getCookies())
                .filter(c -> "XSRF-TOKEN".equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank())
                .reduce((first, second) -> second)
                .orElse(null);
        assertThat(rotatedXsrf).isNotNull();
        assertThat(rotatedXsrf.getValue()).isNotEqualTo(initialXsrf.getValue());

        // 3. Repeated authenticated navigation & session-status work persistently
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(get("/api/v1/auth/me").session(authSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.loginIdentifier").value("SECADMIN01"));
            mockMvc.perform(get("/api/v1/auth/session-status").session(authSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.active").value(true));
        }

        // 4. Stale pre-login CSRF token is rejected with CSRF_INVALID (distinct from FORBIDDEN)
        mockMvc.perform(post("/api/v1/auth/logout")
                        .session(authSession)
                        .cookie(rotatedXsrf)
                        .header("X-XSRF-TOKEN", initialXsrf.getValue()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        // 5. Logout with current CSRF token succeeds and invalidates the session
        mockMvc.perform(post("/api/v1/auth/logout")
                        .session(authSession)
                        .cookie(rotatedXsrf)
                        .header("X-XSRF-TOKEN", rotatedXsrf.getValue()))
                .andExpect(status().isOk());

        assertThat(authSession.isInvalid()).isTrue();
        mockMvc.perform(get("/api/v1/auth/me").session(authSession))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unauthorizedRoleAccessReturnsForbiddenCodeDistinctFromCsrfInvalid() throws Exception {
        ensureUser("1XX26CS099", UserRole.STUDENT, "Student#2026!");

        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie xsrf = csrfRes.getResponse().getCookie("XSRF-TOKEN");

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"1XX26CS099\",\"password\":\"Student#2026!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession studentSession = (MockHttpSession) loginRes.getRequest().getSession(false);

        // Student attempting admin endpoint receives FORBIDDEN (403), not UNAUTHORIZED or CSRF_INVALID
        mockMvc.perform(get("/api/v1/admin/assessment-policies").session(studentSession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Student session remains valid afterwards
        mockMvc.perform(get("/api/v1/auth/me").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.loginIdentifier").value("1XX26CS099"));
    }

    @Test
    void absoluteSessionLifetimeFilterExpiresSessionDeterministicallyWithFixedClock() throws Exception {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-24T04:00:00Z"));
        Clock mutableClock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now.get();
            }
        };

        AbsoluteSessionLifetimeFilter filter = new AbsoluteSessionLifetimeFilter(
                mutableClock,
                Duration.ofHours(8),
                objectMapper
        );

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AbsoluteSessionLifetimeFilter.SESSION_CREATED_AT_ATTR, now.get());
        TestingAuthenticationToken auth = new TestingAuthenticationToken("FAC01", "n/a", "ROLE_TEACHER");
        auth.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(auth);

        try {
            // Before 8 hours: request passes
            MockHttpServletRequest req1 = new MockHttpServletRequest("GET", "/api/v1/auth/me");
            req1.setSession(session);
            MockHttpServletResponse res1 = new MockHttpServletResponse();
            FilterChain passChain = (req, res) -> ((MockHttpServletResponse) res).setStatus(200);
            filter.doFilter(req1, res1, passChain);
            assertThat(res1.getStatus()).isEqualTo(200);
            assertThat(session.isInvalid()).isFalse();

            // At 8 hours + 1 second: session is invalidated with 401 SESSION_EXPIRED
            now.set(now.get().plus(Duration.ofHours(8).plusSeconds(1)));
            SecurityContextHolder.getContext().setAuthentication(auth);
            MockHttpServletRequest req2 = new MockHttpServletRequest("GET", "/api/v1/auth/me");
            req2.setSession(session);
            MockHttpServletResponse res2 = new MockHttpServletResponse();
            filter.doFilter(req2, res2, passChain);
            assertThat(res2.getStatus()).isEqualTo(401);
            assertThat(res2.getContentAsString()).contains("SESSION_EXPIRED");
            assertThat(session.isInvalid()).isTrue();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
