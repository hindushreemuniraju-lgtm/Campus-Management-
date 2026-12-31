# SmartCampus — Database Optimization Report (Phase 11)

## 1. Query Plan Verification (`EXPLAIN (ANALYZE, BUFFERS)`)
- **Notification Unread Polling (`notification_recipients`):** Uses `Index Only Scan` on `idx_notif_recip_user_unread` (`0.441 ms`, `Heap Fetches: 0`).
- **Student Absence Filtering (`attendance_records`):** Previously used `Bitmap Heap Scan` + `Filter: current_status = 'ABSENT'` (`0.122 ms`).

## 2. Flyway `V14__add_phase11_performance_indexes.sql`
Added three targeted composite indexes:
- `idx_att_records_student_status ON attendance_records(student_id, current_status)`
- `idx_assessment_marks_student_status ON assessment_marks(student_id, result_status)`
- `idx_import_jobs_creator_status_created ON timetable_import_jobs(created_by, job_status, created_at DESC)`
