# SmartCampus — Session Reliability Report (Phase 11)

## 1. Session Policy Configuration (`application.yml` / `application-prod.yml`)
- **Sliding Inactivity Timeout:** `60m` (`SESSION_TIMEOUT`, enforced via `SMARTCAMPUS_LAST_USER_ACTIVITY_AT` excluding background notification polling)
- **Absolute Maximum Lifetime:** `480m` / 8 hours (`SESSION_ABSOLUTE_LIFETIME_MINUTES`)
- **Expiry Warning Threshold:** `300s` / 5 minutes (`SESSION_WARNING_SECONDS`, exposed via `GET /api/v1/auth/session-status`)
- **Max Concurrent Sessions:** `5` (`SESSION_MAX_CONCURRENT`, tracked with `HttpSessionEventPublisher` + `SessionRegistryImpl`)
- **Cookie Flags:** `HttpOnly=true`, `SameSite=Lax`, `Secure=${SESSION_COOKIE_SECURE:false}` (`true` default in `prod`)

## 2. Spring Session JDBC Evaluation
Retained standard `HttpSession` + `HttpSessionEventPublisher` for the single-node modular monolith to avoid per-request `SPRING_SESSION` write amplification in PostgreSQL. Enable `spring-session-jdbc` in Phase 12 if horizontal multi-instance scaling or zero-downtime rolling restarts are required.
