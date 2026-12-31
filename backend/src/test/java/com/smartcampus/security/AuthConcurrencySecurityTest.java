package com.smartcampus.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.auth.service.AuthService;
import com.smartcampus.common.domain.UserRole;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Concurrency & security regression tests for Phase 11.1 authentication optimizations.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "smartcampus.security.rate-limit.max-attempts=5000",
                "smartcampus.security.auth-concurrency-limit=16",
                "smartcampus.security.auth-acquire-timeout-ms=3000"
        }
)
@Testcontainers(disabledWithoutDocker = true)
class AuthConcurrencySecurityTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @LocalServerPort
    private int port;

    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthService authService;
    @Autowired private ObjectMapper objectMapper;

    private UserEntity ensureUser(String identifier, UserRole role, String rawPassword, AccountStatus status) {
        return userRepository.findByLoginIdentifier(identifier).orElseGet(() -> {
            RoleEntity roleEntity = roleRepository.findByName(role).orElseThrow();
            return userRepository.save(new UserEntity(
                    UUID.randomUUID(),
                    identifier,
                    passwordEncoder.encode(rawPassword),
                    status,
                    false,
                    null,
                    null,
                    Set.of(roleEntity)
            ));
        });
    }

    @Test
    void concurrentSameUserLoginsDoNotTriggerOptimisticLockFailure() throws Exception {
        ensureUser("CONCUSER01", UserRole.STUDENT, "ConcPass#2026!", AccountStatus.ACTIVE);
        int threads = 12;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Callable<Integer>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                CookieManager cm = new CookieManager();
                cm.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
                HttpClient client = HttpClient.newBuilder().cookieHandler(cm).build();
                HttpResponse<String> csrfRes = client.send(
                        HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/csrf")).GET().build(),
                        HttpResponse.BodyHandlers.ofString()
                );
                JsonNode csrfJson = objectMapper.readTree(csrfRes.body());
                String csrf = csrfJson.get("data").get("token").asText();

                HttpResponse<String> loginRes = client.send(
                        HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/login"))
                                .header("Content-Type", "application/json")
                                .header("X-XSRF-TOKEN", csrf)
                                .POST(HttpRequest.BodyPublishers.ofString("{\"identifier\":\"CONCUSER01\",\"password\":\"ConcPass#2026!\"}"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString()
                );
                return loginRes.statusCode();
            });
        }

        List<Future<Integer>> results = pool.invokeAll(tasks);
        pool.shutdown();
        for (Future<Integer> f : results) {
            assertThat(f.get()).isEqualTo(200);
        }
    }

    @Test
    void postBcryptRevalidationRejectsDisabledAccountAndStaleCredentialVersion() {
        UserEntity disabledUser = ensureUser("CONCDISABLED01", UserRole.STUDENT, "ConcPass#2026!", AccountStatus.DISABLED);
        assertThatThrownBy(() -> authService.completeLoginAndBuildSession(
                disabledUser.getId(),
                disabledUser.getLoginIdentifier(),
                disabledUser.getPasswordChangedAt()
        )).isInstanceOf(BadCredentialsException.class);

        UserEntity activeUser = ensureUser("CONCACTIVE02", UserRole.STUDENT, "ConcPass#2026!", AccountStatus.ACTIVE);
        Instant staleTimestamp = Instant.EPOCH;
        assertThatThrownBy(() -> authService.completeLoginAndBuildSession(
                activeUser.getId(),
                activeUser.getLoginIdentifier(),
                staleTimestamp
        )).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void passwordChangeImmediatelyInvalidatesOldPasswordForSubsequentLogins() throws Exception {
        UserEntity user = ensureUser("CONCPWCHANGE01", UserRole.STUDENT, "OldPass#2026!", AccountStatus.ACTIVE);
        authService.changePassword(user.getId(), "OldPass#2026!", "NewPass#2026!");

        CookieManager cm = new CookieManager();
        cm.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
        HttpClient client = HttpClient.newBuilder().cookieHandler(cm).build();
        HttpResponse<String> csrfRes = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        String csrf = objectMapper.readTree(csrfRes.body()).get("data").get("token").asText();

        HttpResponse<String> oldLogin = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/login"))
                        .header("Content-Type", "application/json")
                        .header("X-XSRF-TOKEN", csrf)
                        .POST(HttpRequest.BodyPublishers.ofString("{\"identifier\":\"CONCPWCHANGE01\",\"password\":\"OldPass#2026!\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(oldLogin.statusCode()).isEqualTo(401);

        HttpResponse<String> newLogin = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/login"))
                        .header("Content-Type", "application/json")
                        .header("X-XSRF-TOKEN", csrf)
                        .POST(HttpRequest.BodyPublishers.ofString("{\"identifier\":\"CONCPWCHANGE01\",\"password\":\"NewPass#2026!\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertThat(newLogin.statusCode()).isEqualTo(200);
    }
}
