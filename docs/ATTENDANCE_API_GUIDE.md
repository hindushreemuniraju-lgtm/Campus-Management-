# SmartCampus — Attendance API Guide

- **Teacher (`ROLE_TEACHER`):**
  - `GET /api/v1/teacher/attendance/eligible-classes?date=YYYY-MM-DD`
  - `GET /api/v1/teacher/attendance/sessions?status=&fromDate=&toDate=&page=&size=`
  - `POST /api/v1/teacher/attendance/sessions` (`{ timetableEntryId, classDate }`)
  - `GET /api/v1/teacher/attendance/sessions/{id}`
  - `PUT /api/v1/teacher/attendance/sessions/{id}/draft` (`{ version, marks }`)
  - `POST /api/v1/teacher/attendance/sessions/{id}/submit` (`{ version, marks }`)
- **Student (`ROLE_STUDENT`):**
  - `GET /api/v1/student/attendance/summary`
  - `GET /api/v1/student/attendance/subjects`
  - `GET /api/v1/student/attendance/history?subjectId=&status=&fromDate=&toDate=&page=&size=`
- **Administrator (`ROLE_ADMIN`, Read-Only):**
  - `GET /api/v1/admin/attendance/overview`, `/sessions`, `/sessions/{id}`, `/students/{id}`, `/reports`, `/reports/export/csv`, `/reports/export/xlsx`
