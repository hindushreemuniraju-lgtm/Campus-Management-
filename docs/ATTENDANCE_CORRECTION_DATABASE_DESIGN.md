# SmartCampus — Attendance Correction Database Design (Flyway V10)

```mermaid
erDiagram
    attendance_records ||--o{ attendance_correction_requests : "requested_for"
    attendance_records ||--o| attendance_correction_audit : "at_most_one_correction"
    attendance_correction_requests ||--o| attendance_correction_audit : "resolved_by"
```

- **`attendance_correction_requests`**: `PENDING`, `APPROVED`, `REJECTED`, `EXPIRED`; partial unique index `uq_att_corr_one_pending_per_record` allows at most one `PENDING` request per `attendance_record_id`.
- **`attendance_correction_audit`**: `UNIQUE(attendance_record_id)` enforces at most one successful `ABSENT -> PRESENT` correction per record; append-only.
- **PostgreSQL Triggers (`V10`):** `protect_submitted_attendance_session()` and `protect_submitted_attendance_record()` block deletion of submitted sessions/records, block modifying `original_submitted_at` or `original_status`, and permit only `ABSENT -> PRESENT` on `current_status`.
