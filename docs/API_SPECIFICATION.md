# SmartCampus — REST API Specification (`/api/v1/`)

All endpoints use the versioned prefix `/api/v1/` and return standardized `ApiResponse<T>` or `ApiError` JSON envelopes.

## 1. Phase 1 Implemented Endpoint
| Method | URL | Role | Response | Notes |
|---|---|---|---|---|
| `GET` | `/api/v1/health` | Public | `200 OK` / `503 Service Unavailable` | Checks PostgreSQL connectivity (`SELECT 1`). No secrets exposed. |

## 2. Planned Endpoints (Phases 4–10)
| Domain | Method | URL | Required Role | Object-Level Check | Validation & Error Codes |
|---|---|---|---|---|---|
| **Auth** | `POST` | `/api/v1/auth/login` | Public (rate-limited) | N/A | Non-blank ID/password; `401` generic error |
| **Auth** | `POST` | `/api/v1/auth/change-password` | Authenticated | Self only | Strong password policy; `400`, `401` |
| **Students** | `GET` | `/api/v1/students/me` | `STUDENT` | Self only | `401`, `403` |
| **Students** | `POST` | `/api/v1/admin/students/bulk-upload` | `ADMIN` | N/A | `.csv`/`.xlsx`, max size, row validation; `400`, `409` |
| **Teachers** | `GET` | `/api/v1/teachers/me/classes` | `TEACHER` | Assigned classes only | `401`, `403` |
| **Departments** | `GET/POST` | `/api/v1/departments` | Authenticated / `ADMIN` | N/A | Unique code; `400`, `409` |
| **Subjects** | `GET/POST` | `/api/v1/subjects` | Authenticated / `ADMIN` | N/A | Unique code; `400`, `409` |
| **Timetable** | `POST` | `/api/v1/admin/timetables/upload` | `ADMIN` | N/A | Conflict detection; `400`, `409` |
| **Timetable** | `GET` | `/api/v1/timetable/my` | `STUDENT` / `TEACHER` | Own section / classes | `401` |
| **Attendance** | `POST` | `/api/v1/attendance/submissions` | `TEACHER` | Assigned session only | No unmarked students; `400`, `403`, `409` |
| **Attendance** | `PATCH` | `/api/v1/attendance/records/{id}/correct` | `TEACHER` | Assigned lecturer only | `ABSENT -> PRESENT` only, `< 24h`, reason required; `403`, `423 Locked` |
| **Corrections** | `POST` | `/api/v1/attendance/correction-requests` | `STUDENT` | Own absent record | Within 24h window; `400`, `423 Locked` |
| **Exams & Marks** | `POST/PUT` | `/api/v1/examinations/{id}/marks` | `TEACHER` | Assigned class only | `0 <= marks <= max`, absent flag; `400`, `403` |
| **Marks** | `GET` | `/api/v1/students/me/marks` | `STUDENT` | Own published marks | `401`, `403` |
| **Notifications** | `GET` | `/api/v1/notifications/history` | `TEACHER` / `ADMIN` | Teacher: own classes | Paginated; `401`, `403` |
| **Announcements** | `GET/POST` | `/api/v1/announcements` | Authenticated / `ADMIN` | Dept/campus scope | `400`, `403` |
| **Study Materials** | `GET/POST` | `/api/v1/study-materials` | Authenticated / `TEACHER` | Subject enrollment | File type/size check; `400`, `403` |
| **Reports & Audit** | `GET` | `/api/v1/admin/audit-logs` | `ADMIN` | N/A | Paginated, date-filtered; `403` |
