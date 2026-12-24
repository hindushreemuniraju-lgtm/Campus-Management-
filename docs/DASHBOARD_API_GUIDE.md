# SmartCampus Phase 5 — Dashboard API Guide

All endpoints return `ApiResponse<T>` (`{ success, data, timestamp }`) or `ApiError` (`{ code, message, details, timestamp }`) and require an authenticated session (`JSESSIONID`) plus `X-XSRF-TOKEN` on mutating requests (`POST`, `PATCH`).

## Administrator Endpoints (`ROLE_ADMIN`)

- `GET /api/v1/admin/dashboard` — Live PostgreSQL counts and department/semester/account distributions.
- `GET /api/v1/admin/departments`, `POST`, `PATCH /departments/{id}`
- `GET /api/v1/admin/academic-years`, `POST`, `PATCH /academic-years/{id}`
- `GET /api/v1/admin/semesters`, `POST`, `PATCH /semesters/{id}`
- `GET /api/v1/admin/sections`, `POST`, `PATCH /sections/{id}`
- `GET /api/v1/admin/subjects`, `POST`, `PATCH /subjects/{id}`
- `GET /api/v1/admin/students?search=&departmentCode=&academicStatus=&page=&size=`
- `POST /api/v1/admin/students` — Individual student + active enrollment + pending `UserEntity` + activation token.
- `GET /api/v1/admin/students/{id}`, `PATCH /api/v1/admin/students/{id}`
- `GET /api/v1/admin/teachers?search=&departmentCode=&status=&page=&size=`
- `PATCH /api/v1/admin/teachers/{id}`
- `GET /api/v1/admin/faculty-assignments`, `POST`, `PATCH /faculty-assignments/{id}/deactivate`

## Teacher Endpoints (`ROLE_TEACHER`)

- `GET /api/v1/teacher/dashboard` — Profile, distinct subject/section/student counts, active assignments.
- `GET /api/v1/teacher/profile`
- `GET /api/v1/teacher/assignments`
- `GET /api/v1/teacher/students?search=&page=&size=` — Strictly scoped to the lecturer's active `faculty_assignments` sections.

## Student Endpoints (`ROLE_STUDENT`)

- `GET /api/v1/student/dashboard` — Profile, active enrollment, enrollment history, active section subjects & lecturers.
- `GET /api/v1/student/profile`
- `GET /api/v1/student/subjects`
