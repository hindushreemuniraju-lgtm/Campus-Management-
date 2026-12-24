# Phase 8 Manual Test Guide

1. Login as a fictional lecturer and submit attendance with at least one `ABSENT` student.
2. Login as that `ABSENT` student and open `/student/attendance/corrections`.
3. Submit a correction request with an explanation and verify the `PENDING` badge and live countdown.
4. Login as the responsible lecturer, open `/teacher/attendance/corrections`, click **Approve (ABSENT → PRESENT)**, enter a mandatory reason, and confirm.
5. Verify the student's attendance percentage recalculates without changing total conducted classes, while audit history at `/admin/attendance/corrections` preserves `Original: ABSENT → New: PRESENT` and the unchanged `originalSubmittedAt`.
6. Verify `ADMIN01`/`ADMIN02` see read-only audit oversight only (no approve/reject/override buttons).
7. Verify 24-hour boundary cases via `Phase8DeadlineBoundaryUnitTest` (`.\mvnw.cmd test "-Dtest=Phase8DeadlineBoundaryUnitTest"`).
