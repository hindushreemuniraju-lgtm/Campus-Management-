# SmartCampus — Self-Hosted Observability Guide (Phase 11)

## 1. Spring Boot Actuator & Micrometer
- `management.endpoints.web.exposure.include: health,info,metrics`
- `/actuator/health` and `/actuator/info` are public with `show-details: never`.
- `/actuator/metrics/**` and all other `/actuator/**` endpoints require `ADMIN` role (`SecurityConfig.java`).

## 2. Diagnostic Logging Hygiene
- `GlobalExceptionHandler` logs unhandled server exceptions without returning stack traces to clients.
- No passwords, activation tokens, CSRF tokens, or session IDs are logged.
- `scripts\check-health.ps1` provides quick local status verification for PostgreSQL, Spring Boot (`8080`), and Vite (`5173`).
