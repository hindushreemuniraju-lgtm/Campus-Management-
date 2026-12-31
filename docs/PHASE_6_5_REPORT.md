# SmartCampus — Phase 6.5 Report
**Faculty Class Swapping, Substitution & Dynamic Timetable Management**

## 1. Summary
Phase 6.5 implements mutual-approval faculty class adjustments (period exchange, temporary substitution, subject replacement, rescheduling, and lab exchange) backed by date-specific timetable overrides (`V15__create_class_adjustment_and_override_tables.sql`) that preserve the published weekly timetable.

## 2. Implemented Components
- **Database (`V15`):** `class_adjustment_policies`, `academic_calendar_holidays`, `class_adjustment_requests`, and `timetable_date_overrides` with a partial unique index `uq_active_timetable_date_override (original_entry_id, override_date) WHERE active = TRUE`.
- **Backend State Machine (`ClassAdjustmentService`):** Supports `PENDING`, `ACCEPTED`, `REJECTED`, `CANCELLED`, `EXPIRED`, `CONFLICTED` with pessimistic row locking (`findByIdForUpdate`), `Asia/Kolkata` expiry checks, duplicate prevention, holiday/attendance conflict checks, and configurable `MUTUAL_ONLY` / `MUTUAL_PLUS_ADMIN` policies.
- **Dynamic Schedule & Attendance Integration:** `PortalTimetableService` overlays active date overrides onto teacher and student weekly schedules without mutating `timetable_entries`. `AttendanceSessionService` authorizes the covering lecturer, blocks the replaced lecturer (`403 FORBIDDEN`), and attributes attendance to the effective subject taught (preserving VTU 85% and 24-hour correction locking).
- **Notifications (`AcademicNotificationEventPublisher`):** Enqueues outbox notifications on request, acceptance (teachers + affected students), rejection, and withdrawal.
- **Frontend:** `TeacherAdjustmentsPage` (`/teacher/adjustments`), `AdminAdjustmentsPage` (`/admin/adjustments`), and `ADJUSTED` indicators in `TimetableGrid`.

## 3. Verification
- **Backend Full Regression Suite (`scripts\run-backend-tests.ps1`):** `55/55 passed` (`0` failures, `0` errors, `0` skipped; includes `Phase6_5ClassAdjustmentIntegrationTest` `2/2` and Flyway `V1`–`V15`).
- **Frontend Checks (`scripts\run-frontend-checks.ps1`):** ESLint `0` errors/warnings, Vitest `33/33` passed across `12/12` files, `tsc -b && vite build` succeeded (`10.51s`).
