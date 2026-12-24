# SmartCampus — Attendance Database Design (Flyway V9)

```mermaid
erDiagram
    timetable_entries ||--o{ attendance_sessions : "scheduled_for"
    attendance_sessions ||--o{ attendance_records : "contains"
    students ||--o{ attendance_records : "marked_in"
    student_enrollments ||--o{ attendance_records : "historical_context"
```

- **`attendance_sessions`**: `UNIQUE(timetable_entry_id, class_date)`, `session_status` (`DRAFT`, `SUBMITTED`), immutable `original_submitted_at` (`TIMESTAMPTZ`), `submitted_by`, `ON DELETE RESTRICT` on `timetable_entry_id`.
- **`attendance_records`**: `UNIQUE(attendance_session_id, student_id)`, `original_status` & `current_status` (`PRESENT`, `ABSENT`, nullable until marked in `DRAFT`), `original_marked_at`, `ON DELETE RESTRICT` on `attendance_session_id` and `student_id`.
