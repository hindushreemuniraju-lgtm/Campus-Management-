# SmartCampus — Security & Privacy Plan

## 1. Core Security Controls
- **Authentication:** BCrypt (`strength=12`) password hashing; generic authentication error messages; account activation status (`PENDING`, `ACTIVE`, `LOCKED`, `DISABLED`).
- **Temporary Student Credentials:** Proposed `FIRST3 + DDMMYYYY` format is predictable and therefore requires additional identity verification before activation, short expiration, and mandatory first-login password change. Randomly generated activation credentials are preferred if approved.
- **Authorization:** Spring Security RBAC (`STUDENT`, `TEACHER`, `ADMIN`) + object-level authorization in service layer. Unimplemented endpoints are locked down (`anyRequest().authenticated()`).
- **Brute-Force & Abuse:** Login rate limiting, account lockout thresholds, and API rate limiting.
- **Input & Upload Safety:** Jakarta Bean Validation, parameterized JPA/JDBC queries (SQL injection prevention), file extension/MIME/size validation for CSV/Excel uploads.
- **Web Security:** Restricted CORS (`http://localhost:5173` in dev), HTTPS & secure cookies in production, XSS-safe React rendering, CSRF protection where cookie-based sessions apply.
- **Secrets & Logging:** Environment variables via `.env` (gitignored); never log passwords, DOBs, tokens, or PII.
- **Least-Privilege DB:** Application DB role restricted from `UPDATE`/`DELETE` on locked attendance and `attendance_audit_logs`.
- **Parent Privacy:** Explicit `consent_given` flag required before sending WhatsApp notifications; configurable data retention and encrypted backups.
