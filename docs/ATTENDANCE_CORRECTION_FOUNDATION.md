# SmartCampus — Phase 8 Correction & Phase 10 Notification Foundation

## Phase 8 Correction Contract (Enforced in Phase 8)
- Only the responsible lecturer (`session.teacher.id`) may correct a submitted record.
- Only `ABSENT -> PRESENT` is permitted, strictly before `originalSubmittedAt + 24 hours` (`AttendanceDeadlinePreview.isCorrectionAllowed`).
- At and after `originalSubmittedAt + 24h`, records are permanently locked even against administrators.
- `original_submitted_at` and `original_status` remain immutable; `current_status` records the updated state with full audit trail.

## Phase 10 Notification Contract (Prepared in Phase 7)
- Triggered only after `SUBMITTED` atomic commit for `ABSENT` records (student name, USN, subject, date, period, lecturer name, authorized institutional contact, `originalSubmittedAt`, and `correctionDeadlineAt`).
