# SmartCampus — Attendance Correction API Guide

- **Student (`ROLE_STUDENT`):**
  - `POST /api/v1/student/attendance/correction-requests` (`{ attendanceRecordId, explanation }`)
  - `GET /api/v1/student/attendance/correction-requests`, `GET /{id}`
- **Teacher (`ROLE_TEACHER`):**
  - `GET /api/v1/teacher/attendance/correction-requests`, `GET /{id}`
  - `POST /api/v1/teacher/attendance/correction-requests/{id}/approve` (`{ reason }`)
  - `POST /api/v1/teacher/attendance/correction-requests/{id}/reject` (`{ reason }`)
  - `POST /api/v1/teacher/attendance/records/{id}/correct` (`{ reason }`)
- **Administrator (`ROLE_ADMIN`, Read-Only):**
  - `GET /api/v1/admin/attendance/corrections/overview`, `/requests`, `/audit`, `/export/csv`, `/export/xlsx`
