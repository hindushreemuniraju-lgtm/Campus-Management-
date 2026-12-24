# SmartCampus — 24-Hour Attendance Deadline Rules

- **Authoritative Rule:** `Instant deadline = originalSubmittedAt.plus(Duration.ofHours(24)); boolean withinWindow = clock.instant().isBefore(deadline);`
- **Boundary Example (`Asia/Kolkata` display):**
  - Submitted: `22 Dec 2026, 10:00:00 AM IST` (`2026-12-22T04:30:00Z`)
  - Deadline: `23 Dec 2026, 10:00:00 AM IST` (`2026-12-23T04:30:00Z`)
  - At `09:59:59 AM IST`: permitted (`isBefore` is `true`).
  - At `10:00:00 AM IST` (exact): denied (`isBefore` is `false`).
- **Scheduler Independence:** Even if `@Scheduled` expiration has not run, every read and mutation evaluates `clock.instant().isBefore(deadline)` directly.
