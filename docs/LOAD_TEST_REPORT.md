# SmartCampus — Self-Hosted Load Test & JVM Profiling Report (Phase 11 & Phase 11.1)

## 1. Test Environment & Conditions
- **Hardware:** 12 logical CPU cores (`Runtime.availableProcessors() = 12`), Windows 11 + Docker Desktop (`postgres:16-alpine` via Testcontainers).
- **BCrypt Single-Thread Baseline:** `797.72 ms` average per `BCryptPasswordEncoder(12).matches(...)` call under full-host workload (`481.57 ms`–`797.72 ms` observed across runs).
- **Isolated Mixed-Workload Suite:** `AuthenticatedMixedWorkloadLoadTest` (`@SpringBootTest(RANDOM_PORT)` + Testcontainers `postgres:16-alpine`, `250` distinct active accounts, real HTTP sessions + CSRF tokens, with test-scoped `rate-limit.max-attempts=5000`).
- **Baseline Unauthenticated Suite:** `tools/loadtest/SmartCampusLoadTest.java` against local `http://localhost:8080/api/v1/health` and `/api/v1/auth/csrf`.

## 2. Phase 11 Baseline (Before Phase 11.1 Optimization)

| Concurrent Users | Total Requests | Success | Failures | Error Rate | Throughput (RPS) | P50 Latency | P95 Latency | P99 Latency | HikariCP Pool | Heap Used | JVM Threads |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **10** | 60 | 60 | 0 | `0.00%` | `32.21` | `38 ms` | `1,475 ms` | `1,478 ms` | `0/12` | `421 MB` | `104` |
| **25** | 150 | 150 | 0 | `0.00%` | `94.31` | `22 ms` | `1,264 ms` | `1,362 ms` | `0/13` | `557 MB` | `214` |
| **50** | 300 | 300 | 0 | `0.00%` | `97.58` | `24 ms` | `1,758 ms` | `1,916 ms` | `0/14` | `357 MB` | `322` |
| **100** | 600 | 600 | 0 | `0.00%` | `109.66` | `23 ms` | `4,535 ms` | `4,983 ms` | `0/16` | `395 MB` | `553` |
| **250** (burst login) | 776 | 564 | 212 | `27.32%` | `15.41` | `682 ms` | `47,002 ms` | `48,831 ms` | `20/20` saturated (`52` waiting) | `419 MB` | `1,195` |

## 3. Phase 11.1 Final Stabilized Measurements

### 3.1 Simultaneous Login Burst + Mixed Authenticated Ops (`10`–`250` Users)
| Concurrent Users | Total Requests | Success (`2xx`) | Controlled Overload (`503`) | Unexpected Failures | Throughput (RPS) | P50 Latency | P95 Latency | P99 Latency | HikariCP Pool (MaxWait) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **10** | 60 | 60 | 0 | `0` (`0.00%`) | `6.73` | `300 ms` | `6,479 ms` | `6,572 ms` | `0/13` (`0`) |
| **25** | 150 | 150 | 0 | `0` (`0.00%`) | `15.74` | `185 ms` | `7,265 ms` | `7,637 ms` | `0/13` (`0`) |
| **50** | 300 | 300 | 0 | `0` (`0.00%`) | `18.82` | `161 ms` | `10,834 ms` | `13,840 ms` | `0/14` (`1`) |
| **100** | 528 | 510 | 18 | `0` (`0.00%`) | `21.39` | `115 ms` | `20,859 ms` | `23,279 ms` | `0/15` (`0`) |
| **250** | 836 | 670 | 166 | `0` (`0.00%`) | `32.21` | `182 ms` | `20,680 ms` | `24,648 ms` | `0/19` (`14`) |

### 3.2 Gradual Login Arrivals (100 Users at 120 ms Stagger)
- `600/600` OK (`0` `503`s, `0` unexpected failures), `20.74 RPS`, `P50=25 ms`, `P95=13,227 ms`, `P99=16,626 ms`, `pool=0/19` (`maxWait=0`).

### 3.3 Already-Authenticated Steady-State Workload (`10`–`250` Users, No BCrypt)
| Concurrent Users | Total Requests | Success | Failures | Error Rate | Throughput (RPS) | P50 Latency | P95 Latency | P99 Latency | HikariCP Pool (MaxWait) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **10** | 60 | 60 | 0 | `0.00%` | `186.92` | `35 ms` | `79 ms` | `171 ms` | `0/19` (`0`) |
| **25** | 150 | 150 | 0 | `0.00%` | `325.85` | `57 ms` | `134 ms` | `177 ms` | `0/21` (`4`) |
| **50** | 300 | 300 | 0 | `0.00%` | `199.81` | `158 ms` | `526 ms` | `701 ms` | `0/23` (`14`) |
| **100** | 600 | 600 | 0 | `0.00%` | `276.94` | `156 ms` | `390 ms` | `442 ms` | `0/26` (`8`) |
| **250** | 1,500 | 1,500 | 0 | `0.00%` | `224.11` | `172 ms` | `417 ms` | `545 ms` | `0/30` (`23`) |

## 4. Baseline Unauthenticated Probe (`SmartCampusLoadTest.java`)

| Concurrent Users | Total Requests | Success | Failures | Error Rate | Throughput (RPS) | P50 Latency | P95 Latency | P99 Latency |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **10** | 100 | 100 | 0 | `0.00%` | `61.86` | `43 ms` | `339 ms` | `375 ms` |
| **25** | 250 | 250 | 0 | `0.00%` | `102.29` | `64 ms` | `966 ms` | `1,067 ms` |
| **50** | 500 | 500 | 0 | `0.00%` | `207.20` | `116 ms` | `396 ms` | `495 ms` |

## 5. Key Engineering Findings
- Eliminating DB connection holding during BCrypt, replacing `@Version` entity saves on `lastLoginAt` with a direct JPQL `UPDATE`, tuning `server.tomcat.accept-count=300` / `threads.max=250`, and adding bounded login concurrency (`auth-concurrency-limit=12`, `auth-acquire-timeout-ms=20000`, `AUTH_BUSY` `503` + `Retry-After: 2`) eliminated HikariCP pool saturation and TCP accept-queue drops (`0` unexpected errors across all tiers).
- Pre-authenticated sessions sustain **250 concurrent active users** (`1,500/1,500` requests, `0.00%` errors, `P95=417 ms`).
- **2,000-User Claim Policy:** Full 2,000 concurrent-user capacity is **not** claimed until measured on target staging hardware.
