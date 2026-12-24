# SmartCampus — Bulk Student Import Guide

- **Two-Step Workflow (`StudentImportService`):**
  1. `POST /api/v1/admin/students/import/preview` — validates file extension (`.csv`/`.xlsx`), size (`<= 5MB`), row count (`<= 2500`), headers, DOB (`YYYY-MM-DD`), USN uniqueness (`HashSet` in-file + DB check), and academic structure (`HashMap` lookups). Creates **no** student or user accounts.
  2. `POST /api/v1/admin/students/import/{batchId}/confirm` — verifies uploading admin, batch expiry (`30m`), and `invalidRows == 0`, then atomically (`@Transactional`) creates `students`, `student_enrollments`, `parents`/`student_parents`, `users` (`PENDING_ACTIVATION`), and audit logs.
- **Templates:** `GET /api/v1/admin/students/import/template?format=csv|xlsx`
- **Error Report:** `GET /api/v1/admin/students/import/{batchId}/errors.csv` (formula-injection escaped).
