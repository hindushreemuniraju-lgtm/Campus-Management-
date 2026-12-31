# SmartCampus — Class Substitution & Attendance Guide

- **Covering Lecturer Authorization:** When a `timetable_date_overrides` record is active for `(timetable_entry_id, class_date)`, `AttendanceSessionService` authorizes **only** `effective_teacher_id` to open and submit attendance for that session. The replaced original lecturer receives `403 FORBIDDEN`.
- **Subject Attribution & VTU 85%:** Attendance records are linked to `effective_subject_id` and `effective_faculty_assignment_id`, ensuring VTU 85% subject-wise attendance counts against the subject actually taught.
- **24-Hour Lock & Retroactive Protection:** Adjustments are blocked if an `attendance_sessions` row already exists for `(entry_id, class_date)`, and the strict 24-hour lecturer-only ABSENT-to-PRESENT correction rule remains unchanged.
