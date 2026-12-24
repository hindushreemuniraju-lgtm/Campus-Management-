# SmartCampus — Production Architecture Plan (Phases 10–12)

## 1. Core Principles
- **Self-Hosted & Independently Maintained:** Java 21 + Spring Boot modular monolith, Spring Security, PostgreSQL 16 (authoritative store), Spring Data JPA/Hibernate, HikariCP, Flyway, Docker, Nginx reverse proxy, and self-hosted Prometheus + Grafana. No Firebase/Supabase replacement and no unnecessary microservices.
- **Security & Integrity Non-Negotiables:** Preserve `ADMIN01`/`ADMIN02`, existing records, VTU `85%` subject-wise attendance requirement, strict 24-hour lecturer-only attendance correction lock, published marks integrity, and all seven UI palettes. Never authorize security-sensitive operations from stale caches.

## 2. Performance & Data Access Standards
- Indexed lookups, DTO projections, database-side aggregation, N+1 prevention (`@EntityGraph` / `JOIN FETCH`), bounded pagination, batch persistence, HikariCP pool sizing, request timeouts, resource limits, and optimistic/pessimistic concurrent-write protection.
- Avoid caching confidential academic records unnecessarily; optional self-hosted Redis is deferred unless justified by measured Phase 11 benchmarks.

## 3. Notification Independence (Phase 10)
- Internal database-backed notifications and a persistent transactional outbox (`notification_outbox`).
- WhatsApp Cloud API, email, and mobile push are optional adapters; external delivery failures never roll back committed attendance, marks, or timetable transactions.
- Bounded retries, idempotency keys for duplicate prevention, delivery status tracking, and failure recovery.

## 4. Phase 11 Load & Performance Testing Scope
- **Workloads:** Concurrent lecturer attendance submission, post-class student attendance views, large timetable uploads, bulk student registration, marks publication, admin reports, concurrent authentication, and background outbox processing.
- **Measured Metrics:** RPS, median/P95/P99 latency, error rate, CPU, memory, HikariCP connection utilization, slow SQL queries, and concurrent transaction behavior — with hardware specs and test conditions recorded before any concurrency claim.

## 5. Phase 12 Reliability & Operational Documentation
- Automated PostgreSQL backups + tested restore drills, structured logs, health checks, Prometheus/Grafana dashboards, graceful shutdown, Flyway migration validation, and deployment rollback runbooks covering server setup, configuration, secrets, DB administration, monitoring, and troubleshooting.
