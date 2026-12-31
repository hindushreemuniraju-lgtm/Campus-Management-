# SmartCampus — Route & API Regression Matrix (Phase 11)

| Role | Route | Primary API Endpoint(s) | Error / Empty State Handling |
| :--- | :--- | :--- | :--- |
| Public | `/`, `/login`, `/activate`, `/forgot-password`, `/reset-password` | `GET /api/v1/health`, `GET /api/v1/auth/csrf`, `POST /api/v1/auth/*` | Bounded 12s timeout; `RouteErrorBoundary` wraps `<Routes>` |
| Student | `/student/dashboard`, `/student/profile`, `/student/subjects` | `GET /api/v1/student/dashboard`, `/student/profile`, `/student/subjects` | Loading skeleton, explicit error alert, empty guard (`!loading && !error`) |
| Student | `/student/timetable`, `/student/attendance`, `/student/attendance/corrections`, `/student/marks` | `GET /api/v1/student/timetable`, `/student/attendance/*`, `/student/marks/*` | VTU 85% per-subject indicator; strict 24h lock |
| Lecturer | `/teacher/dashboard`, `/teacher/assignments`, `/teacher/students`, `/teacher/profile`, `/teacher/timetable` | `GET /api/v1/teacher/*` | Role-guarded (`TEACHER`); `!error` guarded empty states |
| Lecturer | `/teacher/attendance`, `/teacher/attendance/sessions/:id`, `/teacher/attendance/corrections` | `GET/POST /api/v1/teacher/attendance/*` | `error` suppresses empty state; atomic submit |
| Lecturer | `/teacher/marks`, `/teacher/marks/create`, `/teacher/marks/:id`, `/teacher/marks/:id/upload` | `GET/POST/PUT /api/v1/teacher/assessments*` | Distinguishes `401`/`403`/network/`5xx` with Retry; cross-tab `BroadcastChannel` sync |
| Admin | `/admin/dashboard`, `/admin/academics`, `/admin/students`, `/admin/teachers`, `/admin/assignments` | `GET/POST/PATCH /api/v1/admin/*` | `PageResponse` `.content` handling verified |
| Admin | `/admin/timetable`, `/admin/timetable/create`, `/admin/timetable/upload`, `/admin/classrooms`, `/admin/periods` | `GET/POST/PATCH/DELETE /api/v1/admin/timetables*` | Side-by-side OCR review; `Confirm & Publish` gated on resolved entries |
| Admin | `/admin/assessment-policies`, `/admin/marks`, `/admin/attendance`, `/admin/attendance/corrections`, `/admin/notifications`, `/admin/accounts` | `GET/POST /api/v1/admin/*` | `AdminAssessmentPoliciesPage` `PageResponse` fixed + `RouteErrorBoundary` |
| Shared | `/notifications`, `/change-password`, `/unauthorized` | `GET/PATCH /api/v1/notifications*` | Polling stops immediately on logout / `401` |
