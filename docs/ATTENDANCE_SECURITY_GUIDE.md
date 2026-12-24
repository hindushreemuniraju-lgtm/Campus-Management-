# SmartCampus — Attendance Security Guide

- **Role & Object-Level Authorization:** Teachers can only open/mark/submit sessions where `timetableEntry.facultyAssignment.teacher.id == principal.getTeacherId()`. Students can only query `principal.getStudentId()`.
- **No Post-Submission Mutation in Phase 7:** `PUT .../draft` and `POST .../submit` reject `SUBMITTED` sessions with `409 Conflict`. Administrators have read-only reporting endpoints only.
- **Concurrency & Replay Safety:** `findByIdForUpdate` (`PESSIMISTIC_WRITE`) + `version` check prevents concurrent overwrites and duplicate submissions.
- **CSRF & Audit:** All mutations require valid session + `X-XSRF-TOKEN` and emit `AuthAuditService` events.
