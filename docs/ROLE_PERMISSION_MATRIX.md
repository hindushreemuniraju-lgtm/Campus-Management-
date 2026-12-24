# SmartCampus — Role & Permission Matrix

| Capability | STUDENT | TEACHER | ADMIN | Notes / Object-Level Rule |
|---|:---:|:---:|:---:|---|
| Login with USN | Yes | No | No | Mandatory password change on first login |
| Login with Faculty ID / Admin ID | No | Yes | Yes | BCrypt + rate limiting |
| View own dashboard, attendance & published marks | Yes | No | No | Strictly own records (`student_id == current`) |
| View class timetable | Yes | Yes | Yes | Student: own section; Teacher: assigned classes |
| View lecturer contact details | Yes | Yes | Yes | Official institutional contact only |
| Raise attendance correction request | Yes | No | No | Only for own `ABSENT` record within 24h |
| Mark & submit class attendance | No | Yes | No | Only for assigned class sessions |
| Correct `ABSENT` to `PRESENT` (< 24h) | No | Yes | No | Assigned lecturer only; reason mandatory |
| Modify attendance after 24h lock | **No** | **No** | **No** | **Permanently locked for all roles** |
| Enter & update internal test marks | No | Yes | No | Assigned classes only; audit-logged |
| View notification history | No | Yes | Yes | Teacher: assigned classes; Admin: all |
| Bulk upload students / timetables (CSV/Excel) | No | No | Yes | Validated & transactional |
| Manage departments, semesters, sections, subjects | No | No | Yes | Audit-logged |
| View system audit logs & generate reports | No | No | Yes | Append-only logs |
