# SmartCampus — Attendance Correction Concurrency

- `AttendanceCorrectionService.correctAbsentToPresent` acquires `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) on `AttendanceRecordEntity` and **re-evaluates `clock.instant().isBefore(deadline)` after acquiring the lock** so a request delayed on a lock cannot succeed after `T + 24h`.
- `attendance_correction_audit.attendance_record_id` has a `UNIQUE` constraint, guaranteeing at most one successful correction even under racing threads (second thread receives `409 Conflict`).
