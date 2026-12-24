# SmartCampus — Timetable API Guide

All endpoints require authentication (`JSESSIONID`) and `X-XSRF-TOKEN` on `POST`/`PATCH`/`DELETE`.

## Administrator (`ROLE_ADMIN`)
- `GET/POST /api/v1/admin/classrooms`, `PATCH /api/v1/admin/classrooms/{id}`
- `GET/POST /api/v1/admin/periods`, `PATCH /api/v1/admin/periods/{id}`
- `GET /api/v1/admin/timetables/overview`
- `GET/POST /api/v1/admin/timetables`, `GET /api/v1/admin/timetables/{id}`
- `POST /api/v1/admin/timetables/{id}/entries`, `PATCH/DELETE /api/v1/admin/timetables/{id}/entries/{entryId}`
- `POST /api/v1/admin/timetables/{id}/validate`, `POST /api/v1/admin/timetables/{id}/publish`
- `POST /api/v1/admin/timetables/import/preview`, `POST /api/v1/admin/timetables/import/confirm`
- `GET /api/v1/admin/timetables/templates/csv`, `/templates/xlsx`
- `GET /api/v1/admin/timetables/{id}/export/csv`, `/export/xlsx`

## Teacher (`ROLE_TEACHER`)
- `GET /api/v1/teacher/timetable?weekStart=YYYY-MM-DD`
- `GET /api/v1/teacher/timetable/today`
- `GET /api/v1/teacher/timetable/export/csv`, `/export/xlsx`

## Student (`ROLE_STUDENT`)
- `GET /api/v1/student/timetable?weekStart=YYYY-MM-DD`
- `GET /api/v1/student/timetable/today`
- `GET /api/v1/student/timetable/export/csv`, `/export/xlsx`
