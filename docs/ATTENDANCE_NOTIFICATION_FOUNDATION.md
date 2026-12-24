# SmartCampus — Phase 10 Notification Foundation

- **Absence Notification Contract:** Triggered only after `SUBMITTED` commit for `ABSENT` records (student name, USN, subject, class date, period, lecturer name, authorized institutional contact, and exact `correctionDeadlineAt` in `Asia/Kolkata`).
- **Correction Confirmation Contract:** Supports sending a confirmation when an `ABSENT` record is corrected to `PRESENT` within 24 hours, and skipping stale absence dispatches if corrected before dispatch.
- **No External Messages in Phase 8:** External WhatsApp/email delivery and automated activation invitations remain scoped to Phase 10.
