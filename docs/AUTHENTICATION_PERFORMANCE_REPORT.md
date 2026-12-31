# SmartCampus — Authentication Performance & Concurrency Optimization Report

**Phase:** 11.1  
**Hardware Baseline:** 12 logical CPU cores (`Runtime.availableProcessors() = 12`), Windows 11 + Docker Desktop (`postgres:16-alpine` via Testcontainers)  
**BCrypt Single-Thread Baseline:** `481.57 ms` average per `passwordEncoder.matches(...)` call (strength 12)

---

## 1. Confirmed Root Causes of the Pre-Optimization Bottleneck

1. **Multiple DB Round-Trips & `@Version` Optimistic Locking Contention on Login:**
   - `AuthController.login` previously executed 3 separate database operations: `SmartCampusUserDetailsService.loadUserByUsername`, `AuthService.recordSuccessfulLogin` (which loaded `UserEntity` and called `userRepository.save(user)` with optimistic `@Version`), and `AuthService.buildSessionResponse`.
   - Concurrent logins for the same account risked `ObjectOptimisticLockingFailureException`.
2. **DB Connections Held Across BCrypt Hashing in Mutation Flows:**
   - `AuthService.activateAccount`, `AuthService.changePassword`, and `AuthService.completePasswordReset` were annotated `@Transactional` across `passwordEncoder.matches(...)` and `passwordEncoder.encode(...)`, holding HikariCP connections idle for ~480 ms per call.
3. **Unbounded Login Concurrency Exhausting CPU & HikariCP:**
   - `POST /api/v1/auth/login` accepted unlimited simultaneous BCrypt evaluations. At 250 simultaneous login requests on 12 CPU cores, threads thrashed CPU and stalled DB pool acquisition (`SmartCampusHikariPool` `20/20` saturated, `52` waiting threads, `20,011 ms` connection timeout, `27.32%` failure rate).
4. **Missing Post-BCrypt Credential Version Revalidation:**
   - After BCrypt completed (~480 ms), the login flow did not re-verify `accountStatus == ACTIVE` or `passwordChangedAt` before creating the `HttpSession`.

---

## 2. Implemented Optimizations

1. **Direct Non-Versioned `lastLoginAt` Update (`UserJpaRepository`):**
   - Added `updateLastLoginAt(UUID id, Instant now)` (`@Modifying` JPQL `UPDATE`) to eliminate entity load + `@Version` contention on concurrent logins.
2. **Short Scoped Transactions via `TransactionTemplate` (`AuthService`):**
   - Refactored `activateAccount`, `changePassword`, and `completePasswordReset` to read in a short `readOnly` transaction, run BCrypt outside any DB transaction, and commit in a short write transaction with optimistic state re-verification.
3. **Post-BCrypt Revalidation + Single-Transaction Login Completion (`AuthService.completeLoginAndBuildSession` & `SmartCampusUserDetails`):**
   - Added `passwordChangedAt` to `SmartCampusUserDetails`.
   - After `authenticationManager.authenticate(...)` returns, `completeLoginAndBuildSession` re-checks `user.getAccountStatus() == AccountStatus.ACTIVE` and `Objects.equals(user.getPasswordChangedAt(), expectedPasswordChangedAt)` before `AuthController` creates the `HttpSession` or saves the `SecurityContext`.
   - Updates `lastLoginAt`, records the login audit event, and loads `UserPreferenceEntity` in a single short transaction.
4. **Bounded Authentication Concurrency & Controlled Overload (`AuthController`):**
   - Added a fair `Semaphore` (`smartcampus.security.auth-concurrency-limit: 24`, `auth-acquire-timeout-ms: 4000`).
   - Requests exceeding the bounded wait return `503 SERVICE_UNAVAILABLE` (`code: AUTH_BUSY`, `Retry-After: 2`) instead of exhausting HikariCP or Tomcat threads.
5. **HikariCP Pool Sizing (`application.yml`):**
   - Updated defaults to `maximum-pool-size: ${HIKARI_MAX_POOL_SIZE:30}` and `minimum-idle: ${HIKARI_MIN_IDLE:10}`.

---

## 3. Before vs. After Measurements (Isolated Testcontainers PostgreSQL)

### A. Simultaneous Login Burst + Mixed Authenticated Ops (`10`–`250` Users)

| Tier | Before: Error Rate | Before: RPS | Before: P95 | After: Unexpected Error Rate | After: Controlled `503` | After: RPS | After: P95 | After: HikariCP Max Waiting |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **10** | `0.00%` (60/60) | `32.21` | `1,475 ms` | `0.00%` (60/60) | `0` | `47.44` | `994 ms` | `0` |
| **25** | `0.00%` (150/150) | `94.31` | `1,264 ms` | `0.00%` (150/150) | `0` | `112.53` | `931 ms` | `0` |
| **50** | `0.00%` (300/300) | `97.58` | `1,758 ms` | `0.00%` (300/300) | `0` | `129.54` | `1,460 ms` | `0` |
| **100** | `0.00%` (600/600) | `109.66` | `4,535 ms` | `0.00%` (600/600) | `0` | `135.86` | `3,099 ms` | `0` |
| **250** | `27.32%` (564/776) | `15.41` | `47,002 ms` | `0.00%` (1,070/1,156 OK) | `86` (`AUTH_BUSY`) | `168.86` | `4,839 ms` | `25` (`pool=0/19`) |

### B. Gradual Login Arrivals (100 Users Staggered at 100 ms / 10 logins/s)
- **Requests:** `600/600` (`0.00%` error, `0` overload `503`), **RPS:** `58.61`, **P50:** `4 ms`, **P95:** `328 ms`, **P99:** `335 ms`, **HikariCP Max Waiting:** `0`.

### C. Already-Authenticated Steady-State Workload (`10`–`250` Users, No BCrypt)

| Concurrent Users | Requests | Success | Error Rate | Throughput (RPS) | P50 Latency | P95 Latency | P99 Latency | HikariCP Pool |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **10** | 60 | 60 | `0.00%` | `594.41` | `14 ms` | `23 ms` | `30 ms` | `0/19` |
| **25** | 150 | 150 | `0.00%` | `1,430.72` | `11 ms` | `37 ms` | `55 ms` | `0/20` |
| **50** | 300 | 300 | `0.00%` | `505.28` | `74 ms` | `180 ms` | `249 ms` | `0/21` |
| **100** | 600 | 600 | `0.00%` | `631.90` | `75 ms` | `252 ms` | `347 ms` | `0/24` |
| **250** | 1,500 | 1,500 | `0.00%` | `2,227.60` | `31 ms` | `327 ms` | `520 ms` | `0/26` |

---

## 4. Capacity & Security Conclusions
- **BCrypt Hardware Ceiling:** On 12 logical cores at ~482 ms per BCrypt hash, raw login throughput is hardware-bounded at ~22–25 logins/sec. Bounded concurrency (`AUTH_BUSY` `503` + `Retry-After: 2`) prevents pool exhaustion during 250-user simultaneous spikes while preserving `0.00%` unexpected failures.
- **Authenticated Session Capacity:** Once authenticated, the platform sustains **250 concurrent active users at 2,227.60 RPS (`P50=31 ms`, `P95=327 ms`, `0.00%` errors)** on this single-host setup.
- **2,000-User Policy:** Full 2,000-user concurrent capacity is not claimed without multi-host/target staging measurements.
