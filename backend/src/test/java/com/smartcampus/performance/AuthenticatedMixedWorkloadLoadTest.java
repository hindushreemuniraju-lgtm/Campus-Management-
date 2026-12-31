package com.smartcampus.performance;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.UserRole;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import java.lang.management.ManagementFactory;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Isolated Testcontainers Phase 11.1 benchmark suite:
 * 1. Single-thread BCrypt computation baseline.
 * 2. Simultaneous login burst (10, 25, 50, 100, 250 concurrent users) with bounded concurrency tracking.
 * 3. Gradual login arrivals (100 users staggered over 2s).
 * 4. Already-authenticated mixed workload (10, 25, 50, 100, 250 concurrent users) reading/writing
 *    notifications, session/me, and timetable/admin endpoints.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "smartcampus.security.rate-limit.max-attempts=5000"
)
@Testcontainers(disabledWithoutDocker = true)
class AuthenticatedMixedWorkloadLoadTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @LocalServerPort
    private int port;

    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private DataSource dataSource;

    @Test
    void stagedAuthenticatedMixedWorkloadBenchmark() throws Exception {
        RoleEntity studentRole = roleRepository.findByName(UserRole.STUDENT).orElseThrow();
        RoleEntity teacherRole = roleRepository.findByName(UserRole.TEACHER).orElseThrow();
        String encodedPw = passwordEncoder.encode("LoadTest#2026!");
        List<UserEntity> batch = new ArrayList<>();
        for (int i = 0; i < 250; i++) {
            String id = "LOADU" + String.format("%03d", i);
            if (userRepository.findByLoginIdentifier(id).isEmpty()) {
                RoleEntity role = (i % 5 == 0) ? teacherRole : studentRole;
                batch.add(new UserEntity(UUID.randomUUID(), id, encodedPw, AccountStatus.ACTIVE, false, null, null, Set.of(role)));
            }
        }
        if (!batch.isEmpty()) {
            userRepository.saveAll(batch);
        }

        // 0. Measure BCrypt single-thread cost
        long bcryptStart = System.nanoTime();
        for (int i = 0; i < 10; i++) {
            assertThat(passwordEncoder.matches("LoadTest#2026!", encodedPw)).isTrue();
        }
        double avgBcryptMs = (System.nanoTime() - bcryptStart) / 10_000_000.0;
        System.out.printf("BCRYPT_BASELINE|cores=%d|avgMatchesMs=%.2f%n",
                Runtime.getRuntime().availableProcessors(), avgBcryptMs);

        String baseUrl = "http://localhost:" + port;
        HikariPoolMXBean poolMx = (dataSource instanceof HikariDataSource hds) ? hds.getHikariPoolMXBean() : null;

        HttpClient warmClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        warmClient.send(HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        int[] tiers = {10, 25, 50, 100, 250};

        // 1. Simultaneous login burst + mixed ops
        for (int concurrentUsers : tiers) {
            TierResult res = runLoginAndMixedTier(baseUrl, concurrentUsers, 4, 0L, poolMx);
            printMetric("BURST_LOGIN_MIXED", concurrentUsers, res, poolMx);
            if (concurrentUsers <= 100) {
                assertThat(res.unexpectedFailCount).isZero();
            } else {
                assertThat(res.successCount).isGreaterThan(0);
                assertThat(res.unexpectedFailCount).isZero();
            }
        }

        // 2. Gradual login arrivals (100 users staggered over 12,000 ms -> ~8.3 logins/s, safely within 12-core BCrypt ceiling)
        TierResult gradualRes = runLoginAndMixedTier(baseUrl, 100, 4, 120L, poolMx);
        printMetric("GRADUAL_LOGIN_100", 100, gradualRes, poolMx);
        assertThat(gradualRes.unexpectedFailCount).isZero();
        assertThat(gradualRes.overload503Count).isZero();

        // 3. Pre-authenticated steady-state workload (no BCrypt during measurement)
        for (int concurrentUsers : tiers) {
            TierResult preAuthRes = runPreAuthenticatedTier(baseUrl, concurrentUsers, 6, poolMx);
            printMetric("PRE_AUTH_STEADY", concurrentUsers, preAuthRes, poolMx);
            if (concurrentUsers <= 100) {
                assertThat(preAuthRes.unexpectedFailCount).isZero();
            } else {
                assertThat(preAuthRes.unexpectedErrorRatePct()).isLessThan(2.0);
            }
            assertThat(preAuthRes.overload503Count).isZero();
        }
        System.out.printf("BCRYPT_BASELINE_SUMMARY|cores=%d|avgMatchesMs=%.2f%n",
                Runtime.getRuntime().availableProcessors(), avgBcryptMs);
    }

    private void printMetric(String scenario, int users, TierResult res, HikariPoolMXBean poolMx) {
        int activeConns = poolMx != null ? poolMx.getActiveConnections() : -1;
        int idleConns = poolMx != null ? poolMx.getIdleConnections() : -1;
        int totalConns = poolMx != null ? poolMx.getTotalConnections() : -1;
        long heapUsedMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024);
        int threads = ManagementFactory.getThreadMXBean().getThreadCount();
        System.out.printf(
                "%s|users=%d|reqs=%d|ok=%d|overload503=%d|fail=%d|errPct=%.2f|rps=%.2f|p50=%dms|p95=%dms|p99=%dms|dur=%.2fs|pool=%d/%d(idle=%d,maxWait=%d)|heapMB=%d|threads=%d%n",
                scenario, users, res.totalReqs, res.successCount, res.overload503Count, res.unexpectedFailCount,
                res.unexpectedErrorRatePct(), res.rps, res.p50, res.p95, res.p99, res.durationSec,
                activeConns, totalConns, idleConns, res.maxPoolWaiting, heapUsedMb, threads
        );
    }

    private TierResult runLoginAndMixedTier(
            String baseUrl,
            int concurrentUsers,
            int opsPerUser,
            long staggerMsPerUser,
            HikariPoolMXBean poolMx
    ) throws Exception {
        List<Long> latencies = Collections.synchronizedList(new ArrayList<>(concurrentUsers * (opsPerUser + 2)));
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger overload503 = new AtomicInteger();
        AtomicInteger unexpectedFail = new AtomicInteger();
        AtomicInteger maxWaiting = new AtomicInteger();
        List<String> failSamples = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch ready = new CountDownLatch(concurrentUsers);
        CountDownLatch start = new CountDownLatch(1);
        long wallStartNs;

        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<java.util.concurrent.Future<?>> futures = new ArrayList<>(concurrentUsers);
            for (int u = 0; u < concurrentUsers; u++) {
                final int userIdx = u;
                futures.add(pool.submit(() -> {
                    CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
                    HttpClient client = HttpClient.newBuilder()
                            .cookieHandler(cookies)
                            .executor(Executors.newVirtualThreadPerTaskExecutor())
                            .connectTimeout(Duration.ofSeconds(10))
                            .build();
                    ready.countDown();
                    try {
                        start.await();
                        if (staggerMsPerUser > 0) {
                            Thread.sleep(userIdx * staggerMsPerUser);
                        }
                        String identifier = "LOADU" + String.format("%03d", userIdx);

                        long t0 = System.nanoTime();
                        HttpResponse<String> csrfRes = client.send(
                                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/csrf")).GET().build(),
                                HttpResponse.BodyHandlers.ofString());
                        recordStatus(latencies, ok, overload503, unexpectedFail, failSamples, "csrf", csrfRes.statusCode(), csrfRes.body(), t0);
                        if (csrfRes.statusCode() != 200) return;
                        String csrfToken = extractToken(csrfRes.body());

                        long t1 = System.nanoTime();
                        String loginJson = "{\"identifier\":\"" + identifier + "\",\"password\":\"LoadTest#2026!\"}";
                        HttpResponse<String> loginRes = client.send(
                                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/login"))
                                        .header("Content-Type", "application/json")
                                        .header("X-XSRF-TOKEN", csrfToken)
                                        .POST(HttpRequest.BodyPublishers.ofString(loginJson))
                                        .build(),
                                HttpResponse.BodyHandlers.ofString());
                        samplePoolWait(poolMx, maxWaiting);
                        recordStatus(latencies, ok, overload503, unexpectedFail, failSamples, "login", loginRes.statusCode(), loginRes.body(), t1);
                        if (loginRes.statusCode() != 200) return;

                        HttpResponse<String> postLoginCsrf = client.send(
                                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/csrf")).GET().build(),
                                HttpResponse.BodyHandlers.ofString());
                        String activeCsrf = postLoginCsrf.statusCode() == 200 ? extractToken(postLoginCsrf.body()) : csrfToken;

                        executeMixedOps(client, baseUrl, activeCsrf, opsPerUser, latencies, ok, overload503, unexpectedFail, failSamples, poolMx, maxWaiting);
                    } catch (Exception ex) {
                        unexpectedFail.incrementAndGet();
                        if (failSamples.size() < 15) {
                            failSamples.add("EX:" + ex.getClass().getSimpleName() + ":" + ex.getMessage());
                        }
                    }
                }));
            }
            ready.await();
            wallStartNs = System.nanoTime();
            start.countDown();
            for (var f : futures) {
                f.get();
            }
        }
        if (!failSamples.isEmpty()) {
            System.out.println("FAIL_SAMPLES(" + concurrentUsers + "): " + failSamples);
        }
        return summarize(wallStartNs, latencies, ok, overload503, unexpectedFail, maxWaiting);
    }

    private TierResult runPreAuthenticatedTier(
            String baseUrl,
            int concurrentUsers,
            int opsPerUser,
            HikariPoolMXBean poolMx
    ) throws Exception {
        // Authenticate all sessions beforehand
        List<HttpClient> clients = new ArrayList<>(concurrentUsers);
        List<String> csrfTokens = new ArrayList<>(concurrentUsers);
        for (int u = 0; u < concurrentUsers; u++) {
            CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
            HttpClient client = HttpClient.newBuilder()
                    .cookieHandler(cookies)
                    .executor(Executors.newVirtualThreadPerTaskExecutor())
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();
            String identifier = "LOADU" + String.format("%03d", u);
            HttpResponse<String> csrfRes = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/csrf")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            String csrfToken = extractToken(csrfRes.body());
            String loginJson = "{\"identifier\":\"" + identifier + "\",\"password\":\"LoadTest#2026!\"}";
            HttpResponse<String> loginRes = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/login"))
                            .header("Content-Type", "application/json")
                            .header("X-XSRF-TOKEN", csrfToken)
                            .POST(HttpRequest.BodyPublishers.ofString(loginJson))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(loginRes.statusCode()).isEqualTo(200);
            HttpResponse<String> postCsrf = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/csrf")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            clients.add(client);
            csrfTokens.add(extractToken(postCsrf.body()));
        }

        List<Long> latencies = Collections.synchronizedList(new ArrayList<>(concurrentUsers * opsPerUser));
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger overload503 = new AtomicInteger();
        AtomicInteger unexpectedFail = new AtomicInteger();
        AtomicInteger maxWaiting = new AtomicInteger();
        List<String> failSamples = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch ready = new CountDownLatch(concurrentUsers);
        CountDownLatch start = new CountDownLatch(1);
        long wallStartNs;

        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<java.util.concurrent.Future<?>> futures = new ArrayList<>(concurrentUsers);
            for (int u = 0; u < concurrentUsers; u++) {
                final HttpClient client = clients.get(u);
                final String csrf = csrfTokens.get(u);
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        executeMixedOps(client, baseUrl, csrf, opsPerUser, latencies, ok, overload503, unexpectedFail, failSamples, poolMx, maxWaiting);
                    } catch (Exception ex) {
                        unexpectedFail.incrementAndGet();
                        if (failSamples.size() < 15) {
                            failSamples.add("EX:" + ex.getClass().getSimpleName() + ":" + ex.getMessage());
                        }
                    }
                }));
            }
            ready.await();
            wallStartNs = System.nanoTime();
            start.countDown();
            for (var f : futures) {
                f.get();
            }
        }
        if (!failSamples.isEmpty()) {
            System.out.println("FAIL_SAMPLES_PREAUTH(" + concurrentUsers + "): " + failSamples);
        }
        return summarize(wallStartNs, latencies, ok, overload503, unexpectedFail, maxWaiting);
    }

    private void executeMixedOps(
            HttpClient client,
            String baseUrl,
            String activeCsrf,
            int opsPerUser,
            List<Long> latencies,
            AtomicInteger ok,
            AtomicInteger overload503,
            AtomicInteger unexpectedFail,
            List<String> failSamples,
            HikariPoolMXBean poolMx,
            AtomicInteger maxWaiting
    ) throws Exception {
        for (int op = 0; op < opsPerUser; op++) {
            long opStart = System.nanoTime();
            HttpResponse<String> resp;
            String opName;
            if (op == opsPerUser - 1) {
                opName = "read-all";
                resp = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/notifications/read-all"))
                                .header("X-XSRF-TOKEN", activeCsrf)
                                .POST(HttpRequest.BodyPublishers.noBody())
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
            } else {
                opName = switch (op % 4) {
                    case 0 -> "/api/v1/auth/me";
                    case 1 -> "/api/v1/notifications/unread-count";
                    case 2 -> "/api/v1/notifications?page=0&size=10";
                    default -> "/api/v1/auth/session-status";
                };
                resp = client.send(
                        HttpRequest.newBuilder(URI.create(baseUrl + opName)).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
            }
            samplePoolWait(poolMx, maxWaiting);
            recordStatus(latencies, ok, overload503, unexpectedFail, failSamples, opName, resp.statusCode(), resp.body(), opStart);
        }
    }

    private void samplePoolWait(HikariPoolMXBean poolMx, AtomicInteger maxWaiting) {
        if (poolMx != null) {
            int awaiting = poolMx.getThreadsAwaitingConnection();
            maxWaiting.accumulateAndGet(awaiting, Math::max);
        }
    }

    private void recordStatus(
            List<Long> latencies,
            AtomicInteger ok,
            AtomicInteger overload503,
            AtomicInteger unexpectedFail,
            List<String> failSamples,
            String stage,
            int statusCode,
            String body,
            long startNs
    ) {
        latencies.add((System.nanoTime() - startNs) / 1_000_000L);
        if (statusCode >= 200 && statusCode < 300) {
            ok.incrementAndGet();
        } else if (statusCode == 503) {
            overload503.incrementAndGet();
        } else {
            unexpectedFail.incrementAndGet();
            if (failSamples.size() < 15) {
                String snippet = body == null ? "" : body.substring(0, Math.min(140, body.length()));
                failSamples.add(stage + "->HTTP_" + statusCode + ":" + snippet);
            }
        }
    }

    private TierResult summarize(
            long wallStartNs,
            List<Long> latencies,
            AtomicInteger ok,
            AtomicInteger overload503,
            AtomicInteger unexpectedFail,
            AtomicInteger maxWaiting
    ) {
        double elapsedSec = Math.max(0.001, (System.nanoTime() - wallStartNs) / 1_000_000_000.0);
        List<Long> sorted = new ArrayList<>(latencies);
        Collections.sort(sorted);
        int total = ok.get() + overload503.get() + unexpectedFail.get();
        return new TierResult(
                total,
                ok.get(),
                overload503.get(),
                unexpectedFail.get(),
                total / elapsedSec,
                elapsedSec,
                percentile(sorted, 0.50),
                percentile(sorted, 0.95),
                percentile(sorted, 0.99),
                maxWaiting.get()
        );
    }

    private String extractToken(String json) {
        try {
            JsonNode node = objectMapper.readTree(json);
            return node.path("data").path("token").asText("");
        } catch (Exception ex) {
            return "";
        }
    }

    private static long percentile(List<Long> sorted, double p) {
        if (sorted.isEmpty()) return 0;
        int idx = Math.min(sorted.size() - 1, Math.max(0, (int) Math.ceil(sorted.size() * p) - 1));
        return sorted.get(idx);
    }

    private record TierResult(
            int totalReqs,
            int successCount,
            int overload503Count,
            int unexpectedFailCount,
            double rps,
            double durationSec,
            long p50,
            long p95,
            long p99,
            int maxPoolWaiting
    ) {
        double unexpectedErrorRatePct() {
            return totalReqs == 0 ? 0.0 : (unexpectedFailCount * 100.0) / totalReqs;
        }
    }
}
