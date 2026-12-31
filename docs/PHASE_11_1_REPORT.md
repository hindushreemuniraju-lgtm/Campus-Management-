# SmartCampus — Phase 11.1 Completion Report
**Authentication Performance, Concurrency & Shutdown Stabilization**

---

## 1. Root Causes Identified & Resolved

1. **Authentication Database & CPU Contention:**
   - `AuthController.login` previously executed 3 separate DB round-trips and saved `UserEntity` with `@Version` optimistic locking on `lastLoginAt`.
   - `AuthService.activateAccount`, `changePassword`, and `completePasswordReset` held `@Transactional` connections across BCrypt calls (`BCryptPasswordEncoder(12)` averaging `481.57 ms`–`797.72 ms` per hash on 12 logical cores).
   - Unbounded simultaneous BCrypt evaluations saturated CPU and `SmartCampusHikariPool` (`20/20`, `52` waiting threads, `20,011 ms` timeout, `27.32%` failure rate).
2. **Tomcat Socket Accept Queue & Bounded Login Concurrency:**
   - Under 250 simultaneous TCP connections, Tomcat's default `accept-count=100` dropped connections (`57` unexpected failures).
   - Tuning `server.tomcat.accept-count=300`, `server.tomcat.threads.max=250`, `auth-concurrency-limit=12` (matching 12 logical CPU cores), and `auth-acquire-timeout-ms=20000` eliminated unexpected failures (`0` unexpected errors across all tiers) while shedding excess burst load cleanly with `503 AUTH_BUSY` + `Retry-After: 2`.
3. **Notification Scheduler vs. Stopped Testcontainers & Surefire 30s Shutdown Timeout:**
   - `@EnableScheduling` on `SmartCampusApplication` kept `scheduling-1` threads active in cached Spring test contexts after individual Testcontainers `PostgreSQLContainer` instances stopped, causing `Connection refused` / `20s` HikariCP timeouts and triggering Surefire's 30s JVM kill.
   - Moved `@EnableScheduling` to [`SchedulingConfig.java`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/main/java/com/smartcampus/config/SchedulingConfig.java) (`@ConditionalOnProperty(name = "smartcampus.scheduling.enabled", havingValue = "true", matchIfMissing = true)`), disabled background scheduling in [`application.properties`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/test/resources/application.properties), and configured `spring.lifecycle.timeout-per-shutdown-phase: 10s` and `spring.task.scheduling.shutdown.await-termination: true` in [`application.yml`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/main/resources/application.yml).

---

## 2. Modified & Added Files

- [`SmartCampusUserDetails.java`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/main/java/com/smartcampus/security/SmartCampusUserDetails.java)
- [`UserJpaRepository.java`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/main/java/com/smartcampus/auth/persistence/repository/UserJpaRepository.java)
- [`AuthService.java`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/main/java/com/smartcampus/auth/service/AuthService.java)
- [`AuthController.java`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/main/java/com/smartcampus/auth/controller/AuthController.java)
- [`SmartCampusApplication.java`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/main/java/com/smartcampus/SmartCampusApplication.java)
- [`SchedulingConfig.java`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/main/java/com/smartcampus/config/SchedulingConfig.java)
- [`application.yml`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/main/resources/application.yml)
- [`application.properties`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/test/resources/application.properties)
- [`AuthConcurrencySecurityTest.java`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/test/java/com/smartcampus/security/AuthConcurrencySecurityTest.java)
- [`AuthenticatedMixedWorkloadLoadTest.java`](file:///c:/CAMPUS%20MANAGEMENT/backend/src/test/java/com/smartcampus/performance/AuthenticatedMixedWorkloadLoadTest.java)

---

## 3. Verification Results

- **Complete Backend Regression Suite (`scripts\run-backend-tests.ps1`):** `58/58` tests executed, `0` failures, `0` errors, `0` skipped (`BUILD SUCCESS`, clean Surefire JVM exit with zero scheduler errors or shutdown timeouts).
- **`AuthenticatedMixedWorkloadLoadTest`:** `0` unexpected failures across all tiers:
  - `BURST_LOGIN_MIXED` (`10, 25, 50` users): `0.00%` error, `0` `503`s.
  - `BURST_LOGIN_MIXED` (`100` users): `510/528` OK, `18` controlled `503 AUTH_BUSY`, `0` unexpected failures.
  - `BURST_LOGIN_MIXED` (`250` users): `670/836` OK, `166` controlled `503 AUTH_BUSY`, `0` unexpected failures.
  - `GRADUAL_LOGIN_100` (`100` users at `120 ms` stagger): `600/600` OK (`0` `503`s, `0` failures, `P50=25 ms`, `P95=13,227 ms`).
  - `PRE_AUTH_STEADY` (`10`–`250` users): `100%` success (`1,500/1,500` at `250` users, `0.00%` error, `P50=172 ms`, `P95=417 ms`).
- **Frontend Checks (`scripts\run-frontend-checks.ps1`):** ESLint `0` errors/warnings, Vitest `33/33` (`12/12` files), `tsc -b && vite build` passed.
- **2,000-User Policy:** Full 2,000 concurrent-user capacity is not claimed without measured evidence on target staging hardware.
