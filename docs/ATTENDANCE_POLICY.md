# SmartCampus — Attendance & Strict 24-Hour Correction Policy

## 1. Mandatory Business Rules
1. **Submission:** Only the assigned lecturer marks `PRESENT` or `ABSENT` for all enrolled students in a `class_session` (unmarked students must be reviewed before confirmation).
2. **Timestamps:** `submitted_at` is stored in UTC (`TIMESTAMPTZ`), `lock_at = submitted_at + 24 hours`. Display uses `Asia/Kolkata`.
3. **Correction Window (`now < lock_at`):**
   - Only the **assigned lecturer** may change `ABSENT -> PRESENT` (never `PRESENT -> ABSENT`).
   - Students may raise correction requests, which **never** extend the 24-hour deadline.
   - Correction reason is mandatory; previous status, new status, lecturer ID, and timestamp are recorded in `attendance_audit_logs`.
   - `submitted_at` is never reset.
4. **Permanent Locking (`now >= lock_at`):**
   - **No role** (Student, Teacher, or Admin) can modify attendance through the application.
   - Backend enforces deadline using an injectable `java.time.Clock`.
   - PostgreSQL enforces immutability via `BEFORE UPDATE` trigger checking `NOW() >= lock_at` and revoking `DELETE` / `TRUNCATE` from the application DB role.
   - *Limitation:* Privileged infrastructure/DB superusers (`postgres`) can bypass triggers; therefore production DB superuser access must be restricted to infrastructure admins and audited.

## 2. Attendance State-Transition Diagram

```mermaid
stateDiagram-v2
    [*] --> PRESENT : Teacher submits PRESENT
    [*] --> ABSENT : Teacher submits ABSENT
    ABSENT --> CORRECTION_REQUESTED : Student raises request (now < lock_at)
    CORRECTION_REQUESTED --> PRESENT : Assigned lecturer approves (now < lock_at)
    ABSENT --> PRESENT : Assigned lecturer corrects directly (now < lock_at)
    PRESENT --> LOCKED : 24h deadline reached (now >= lock_at)
    ABSENT --> LOCKED : 24h deadline reached (now >= lock_at)
    CORRECTION_REQUESTED --> LOCKED : 24h deadline reached (now >= lock_at)
```
