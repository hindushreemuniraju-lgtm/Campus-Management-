# Phase 8 Practice Exercises

1. Modify `DeadlineBoundaryLab.java` to test `deadline.minusNanos(1000)` (`true`) vs `deadline` (`false`).
2. Add a `WITHDRAWN` state guard to `RequestStateTransitionLab.java` and verify terminal states throw `IllegalStateException`.
3. Inspect `V10__create_attendance_correction_tables.sql` and explain how `uq_att_corr_one_pending_per_record` allows a student to have historical `REJECTED` requests without blocking a future `PENDING` request.
