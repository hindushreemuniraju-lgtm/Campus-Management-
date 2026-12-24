# SmartCampus — Scalability & Performance Plan

- **Scale Distinction:** Designed for **2,000+ registered users** (students, lecturers, admins). Concurrent active users are a subset (e.g., peak morning attendance submission bursts).
- **Load Testing Targets (Phase 11 — Apache JMeter):**
  - Scenarios for **100**, **300**, and **500 concurrent users** (plus stress test if required).
  - Provisional targets (to be verified, not claimed prior to testing): p95 API latency `< 250ms`, error rate `< 0.1%`.
- **Key Mechanisms:**
  - **HikariCP:** Bounded connection pool (`maximum-pool-size: 20`, `minimum-idle: 5`).
  - **Query Efficiency:** Indexed foreign keys (`usn`, `session_date`, `student_id`), pagination on list endpoints, `JOIN FETCH` / `@EntityGraph` to prevent N+1 queries, `spring.jpa.open-in-view=false`.
  - **Batching & Async:** JDBC batching for bulk CSV/Excel uploads; transactional outbox + async worker for WhatsApp API calls.
  - **Frontend:** Vite code splitting, locally hosted `@fontsource/inter`, GPU-only animations (`transform`/`opacity`).
  - **Operations:** Actuator health checks, structured logging, automated PostgreSQL backups, stateless API nodes for horizontal scaling.
