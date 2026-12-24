# SmartCampus — 14-Phase Development Roadmap

1. **Phase 1:** Environment setup, architecture, Docker/PostgreSQL/Flyway foundation, `/api/v1/health`, and premium animated Bento UI + Light/Dark/System themes.
2. **Phase 2:** Core Java fundamentals & OOP learning exercises + domain modeling.
3. **Phase 3:** Full PostgreSQL schema migrations (Flyway) and JPA entity/repository layer.
4. **Phase 4:** Spring Security authentication (USN login, Faculty login, BCrypt, rate limiting, first-login password change) and bulk CSV/Excel student registration.
5. **Phase 5:** Functional Student, Teacher, and Administrator dashboards.
6. **Phase 6:** Timetable Excel/CSV upload, conflict detection, and class session generation.
7. **Phase 7:** Attendance marking, confirmation, and percentage calculation.
8. **Phase 8:** Strict 24-hour attendance correction workflow, database-level permanent locking, and VTU 85% minimum attendance policy.
9. **Phase 9 (Current):** Internal assessment policy configuration, marks management, bulk upload, academic performance reports, and mobile-first responsive frontend readiness.
10. **Phase 10:** Internal database-backed notifications & persistent transactional outbox with optional adapters for WhatsApp, email, and mobile push (bounded retries, duplicate prevention, delivery status tracking, failure isolation so external failures never roll back academic transactions).
11. **Phase 11:** Comprehensive security, performance and load testing (realistic campus workloads: concurrent attendance submission, post-class student views, timetable/student bulk uploads, marks publication, admin reports, concurrent auth, background notifications; measuring RPS, median/P95/P99 latency, error rate, CPU/memory, HikariCP pool utilization, slow SQL, and hardware/test conditions).
12. **Phase 12:** Production backend, database and web deployment (Docker-based Java 21 Spring Boot + PostgreSQL + Nginx reverse proxy + self-hosted Prometheus & Grafana monitoring + optional self-hosted Redis only if justified; automated backups & tested restoration, graceful shutdown, rollback procedures, and full operational documentation).
13. **Phase 13:** Android, iOS and PWA development using the existing React frontend and appropriate mobile packaging.
14. **Phase 14:** Signed application builds, distribution, release testing and operational readiness.

> See [`PRODUCTION_ARCHITECTURE_PLAN.md`](file:///c:/CAMPUS%20MANAGEMENT/docs/PRODUCTION_ARCHITECTURE_PLAN.md) for the self-hosted production architecture, performance, reliability, and operational documentation plan.
