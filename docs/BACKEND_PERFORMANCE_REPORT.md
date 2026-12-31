# SmartCampus — Backend Performance Report (Phase 11)

## 1. Configuration & Concurrency Architecture
- **Connection Pool:** HikariCP `SmartCampusHikariPool` (`maximum-pool-size: 20`, `minimum-idle: 5`, `connection-timeout: 20000 ms`).
- **Session Management:** `server.servlet.session.timeout: 60m`, `absolute-max-lifetime-minutes: 480`, `max-concurrent-sessions: 5`.
- **Bounded Background Executors:**
  - `NotificationOutboxWorker`: `batch-size: 25`, `poll-delay-ms: 5000`, `claim-lease-seconds: 120`.
  - `IntelligentTimetableImportService`: fixed `ExecutorService` (`worker-threads: 2`, capped at `4`), `max-file-bytes: 10 MB`, `max-pages: 8`, `max-image-dimension: 4096 px`.

## 2. Measured HTTP Benchmark (`SmartCampusLoadTest`)
- **10 users:** `61.86` RPS, P50 `43 ms`, P95 `339 ms`, `0.00%` error
- **25 users:** `102.29` RPS, P50 `64 ms`, P95 `966 ms`, `0.00%` error
- **50 users:** `207.20` RPS, P50 `116 ms`, P95 `396 ms`, `0.00%` error (all within `< 500 ms` read P95 target at 50 users).
