# SmartCampus Phase 7 — Attendance Architecture

```mermaid
flowchart LR
    TUI["Teacher UI\n(/teacher/attendance & Register)"] -->|Session + X-XSRF-TOKEN| SEC["Spring Security RBAC"]
    SUI["Student UI\n(/student/attendance)"] --> SEC
    AUI["Admin UI\n(/admin/attendance)"] --> SEC
    SEC -->|/api/v1/teacher/attendance/**| TCTL["TeacherAttendanceController"]
    SEC -->|/api/v1/student/attendance/**| SCTL["StudentAttendanceController"]
    SEC -->|/api/v1/admin/attendance/**| ACTL["AdminAttendanceController (Read-Only)"]
    TCTL --> SES["AttendanceSessionService\n(Timetable Eligibility + Atomic Submit)"]
    SCTL --> STAT["AttendanceStatisticsService\n(AttendanceCalculator + Aggregates)"]
    ACTL --> STAT
    SES --> PG[("PostgreSQL 16 (V9)\nattendance_sessions & attendance_records")]
    STAT --> PG
```
