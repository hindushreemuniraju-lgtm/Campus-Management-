# SmartCampus Phase 8 — Attendance Correction Architecture

```mermaid
flowchart LR
    SUI["Student Corrections UI\n(/student/attendance/corrections)"] -->|Session + X-XSRF-TOKEN| SEC["Spring Security RBAC"]
    TUI["Teacher Inbox & Direct Register\n(/teacher/attendance/corrections)"] --> SEC
    AUI["Admin Read-Only Audit UI\n(/admin/attendance/corrections)"] --> SEC
    SEC --> SVC["AttendanceCorrectionService\n(PESSIMISTIC_WRITE + Clock.instant().isBefore(deadline))"]
    SVC --> PG[("PostgreSQL 16 (V10)\nattendance_correction_requests\nattendance_correction_audit\nDB Triggers on submitted records")]
```
