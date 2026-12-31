# SmartCampus — Phase 6.5 Manual Test Guide

1. **Lecturer Substitution Request:** Sign in as Lecturer A -> `/teacher/adjustments` -> submit a `TEMPORARY_SUBSTITUTE` request to Lecturer B for a scheduled date. Confirm status is `PENDING` and student `/student/timetable` is unchanged.
2. **Mutual Acceptance:** Sign in as Lecturer B -> `/teacher/adjustments` -> Incoming -> click **Accept**. Verify status becomes `ACCEPTED`, student/teacher notifications arrive, and `/student/timetable` shows the `ADJUSTED` badge.
3. **Attendance Attribution:** Open `/teacher/attendance` as Lecturer B for that date and verify the covered class appears and records attendance under the effective subject.
4. **Admin Oversight (`/admin/adjustments`):** Verify counts, filter by status, and test toggling `MUTUAL_ONLY` vs `MUTUAL_PLUS_ADMIN`.
