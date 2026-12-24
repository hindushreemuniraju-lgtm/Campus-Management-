# SmartCampus — Attendance Correction Audit Guide

- Every `ABSENT -> PRESENT` transition atomically writes an `AttendanceCorrectionAuditEntity` record inside the same `@Transactional` boundary as `record.applyApprovedCorrection()` and request resolution.
- Preserves `previousStatus` (`ABSENT`), `newStatus` (`PRESENT`), `originalSubmittedAt`, `correctionDeadlineAt`, `correctedAt`, `correctionReason`, `correctionOrigin` (`STUDENT_REQUEST` or `LECTURER_DIRECT`), and `correlationId`.
- Administrators view audit logs read-only at `/admin/attendance/corrections` and can export CSV/Excel reports.
