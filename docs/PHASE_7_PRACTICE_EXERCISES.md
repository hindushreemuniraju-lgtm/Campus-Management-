# Phase 7 Practice Exercises

1. Modify `AttendancePercentageLab.java` to flag any attendance strictly below `85%` using exact `present * 100 < 85 * total` arithmetic as `"Attendance Shortage"`.
2. Extend `AttendanceSubmissionTimeLab.java` to test `clock.instant().isBefore(deadline)` at `23h59m59s` (`true`) and `24h00m00s` (`false`).
3. Inspect `AttendanceSessionService.submitSession` and explain how `@Lock(LockModeType.PESSIMISTIC_WRITE)` + `version` prevents double-submission race conditions.
