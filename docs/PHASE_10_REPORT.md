# SmartCampus — Phase 10 Completion Report

## 1. Summary
Phase 10 (**Notification Management, Automated Communication and Persistent Transactional Outbox**) has been implemented and verified. Existing PostgreSQL records, `ADMIN01`/`ADMIN02`, Flyway `V1`–`V11`, the VTU 85% attendance policy, the strict 24-hour attendance correction lock, and all seven UI palettes were preserved. **Phase 11 has not been started.**

---

## 2. Implemented Capabilities
- **Flyway `V12__create_notification_and_outbox_tables.sql`:** Added `notification_templates`, `notifications`, `notification_recipients`, `notification_preferences`, `notification_outbox`, `notification_delivery_attempts`, `notification_audit_logs`, `campus_announcements`, and `push_device_registrations`.
- **Transactional Outbox & Worker (`NotificationOutboxService`, `NotificationOutboxWorker`):** Same-transaction enqueueing with `deduplication_key`, pessimistic claim locking, stale-claim recovery, exponential backoff with bounded jitter, and pre-delivery re-verification (skipping expired items, user-disabled preferences, or corrected attendance absences).
- **Channel Strategy & Mock Adapters (`NotificationProviderFactory`):** `InAppNotificationProvider` (live PostgreSQL), `EmailNotificationProvider` (mock by default), `WhatsAppNotificationProvider` (mock by default, guardian consent gated), and `PushNotificationProvider` (mock by default, Phase 13 mobile readiness).
- **Academic & Auth Event Hooks (`AcademicNotificationEventPublisher`):** Wired into `AuthService` (token invalidation + `ACCOUNT_INVITATION` / `PASSWORD_RESET`), `AttendanceSessionService`, `AttendanceCorrectionService`, `TimetableManagementService`, and `AssessmentManagementService`.
- **Notification Centre, Preferences, Announcements & Monitoring UI:** Live unread badge in `AuthenticatedShell`, `/notifications` (`NotificationsPage`), and `/admin/notifications` (`AdminNotificationsPage`).

---

## 3. Verified Automated & Live Results

| Check | Command / Target | Result |
| :--- | :--- | :--- |
| Backend full regression suite | `.\mvnw.cmd test` | **45/45 passed** (`0` failures, `0` errors, `0` skipped; Testcontainers `postgres:16-alpine` + Flyway `V1`–`V12` + `SessionAndCsrfRegressionTest` 3/3 + `NotificationOutboxUnitTest` 2/2 + `Phase10NotificationIntegrationTest` 1/1 + all Phase 1–9 tests) |
| Live PostgreSQL & Flyway | `smartcampus-postgres` (`flyway_schema_history`) | **V1–V12 applied** (`12/12` `success = t`); `ADMIN01` & `ADMIN02` preserved (`ACTIVE`) |
| Live Backend & Frontend | `GET /api/v1/health` & `GET http://localhost:5173` | **Backend `UP` (`DB: CONNECTED`)** · **Frontend HTTP `200`** |
| Frontend ESLint | `npm run lint` | **0 errors, 0 warnings** |
| Frontend Vitest | `npx vitest run --no-file-parallelism` | **30/30 passed** across 10 test files (`SessionPersistence.test.tsx` 3/3, `RouteRegression.test.tsx` 4/4, `AuthTimeout.test.tsx` 1/1, `Phase10Notifications.test.tsx` 1/1 + all Phase 1–9 tests) |
| Frontend production build | `npm run build` (`tsc -b && vite build`) | **Passed** (`2500 modules transformed`) |
| Phase 10 Java Learning Labs | `java learning/phase-10-notification-management/*.java` (12 files) | **12/12 passed** (`exit code 0`) |

---

## 4. Mock vs Real Delivery & Known Limitations

- **Mock vs Real External Delivery:** `InAppNotificationProvider` writes real notifications to PostgreSQL. `EmailNotificationProvider`, `WhatsAppNotificationProvider`, and `PushNotificationProvider` are **disabled by default** (`enabled=false`) and operate in **local mock mode** (`ACCEPTED` with `mock-*` IDs); no real emails, WhatsApp messages, or native push notifications were sent.
- **Manual Browser Walkthrough:** Automated `chrome_devtools` MCP browser driving was unavailable in this environment, and authenticated role flows require your manual sign-in (`ADMIN01`/`ADMIN02`, student `1SV25CS055`, and lecturer accounts). Live browser walkthroughs across Phase 6–10 workflows (including `/admin/assessment-policies`, `/notifications`, `/admin/notifications`, `/activate`, and all 7 UI palettes) remain **pending your manual verification** at `http://localhost:5173` (see [`PHASE_10_MANUAL_TEST_GUIDE.md`](file:///c:/CAMPUS%20MANAGEMENT/docs/PHASE_10_MANUAL_TEST_GUIDE.md)).
- **Session & CSRF Architecture:**
  - **Inactivity & Absolute Lifetime:** Sliding inactivity timeout defaults to `60m` (`SESSION_TIMEOUT`), enforced alongside a configurable `480m` (`SESSION_ABSOLUTE_LIFETIME_MINUTES`) absolute session lifetime via `AbsoluteSessionLifetimeFilter` and `GET /api/v1/auth/session-status` (warning threshold `300s`).
  - **Session Fixation & CSRF Rotation:** `AuthController.login()` invokes `CompositeSessionAuthenticationStrategy` (`ChangeSessionIdAuthenticationStrategy`, `ConcurrentSessionControlAuthenticationStrategy` with `HttpSessionEventPublisher`, `RegisterSessionAuthenticationStrategy`, and `CsrfAuthenticationStrategy`), saves `SecurityContext` via `HttpSessionSecurityContextRepository`, and eagerly emits the rotated `XSRF-TOKEN` cookie.
  - **HTTP Error Differentiation:** Backend returns `code: "CSRF_INVALID"` vs `code: "FORBIDDEN"` on `403`, and `code: "UNAUTHORIZED"` / `"SESSION_EXPIRED"` on `401`. Frontend `apiClient.ts` and `AuthContext.tsx` preserve authenticated state across transient `5xx`/`429`/`403`/timeout failures, deduplicate concurrent CSRF refreshes, and clear `user` (and stop notification polling) only on confirmed `401`.
  - **Spring Session JDBC Evaluation:** Standard `HttpSession` + `HttpSessionEventPublisher` is retained for the single-node modular monolith to avoid per-request PostgreSQL `SPRING_SESSION` write amplification; if horizontal multi-instance scaling or zero-downtime rolling restarts are introduced in Phase 12, enable `spring-session-jdbc` backed by the existing PostgreSQL database.
- **Future External Configuration (Optional):** Institutional SMTP (`SMTP_EMAIL_ENABLED`, `SMTP_HOST`, `SMTP_USERNAME`, `SMTP_PASSWORD`), official Meta WhatsApp Cloud API (`WHATSAPP_CLOUD_ENABLED` + approved templates), and Phase 13 native push (`PUSH_DELIVERY_ENABLED`).
