# SmartCampus Phase 6 — Timetable Architecture

```mermaid
flowchart LR
    UI["React Timetable UI\n(WeeklyTimetableGrid / DayScheduleList / UploadWizard)"] -->|Session + X-XSRF-TOKEN| SEC["Spring Security RBAC"]
    SEC -->|/api/v1/admin/timetables/**| ADM["AdminTimetableController\n& AdminClassroomPeriodController"]
    SEC -->|/api/v1/teacher/timetable/**| TCH["TeacherTimetableController"]
    SEC -->|/api/v1/student/timetable/**| STU["StudentTimetableController"]
    ADM --> MGT["TimetableManagementService"]
    ADM --> IMP["TimetableImportService\n(Apache POI & Commons CSV)"]
    MGT --> CONF["TimetableConflictService\n(Half-open interval + date overlap)"]
    IMP --> CONF
    TCH --> PORT["PortalTimetableService\n(Asia/Kolkata Clock + Exports)"]
    STU --> PORT
    MGT --> PG[("PostgreSQL 16 (V8)\nclassrooms, period_configurations,\ntimetable_versions, timetable_entries,\ntimetable_upload_batches")]
    PORT --> PG
```

## Key Architectural Highlights
- **Draft-First Lifecycle:** Manual creation and CSV/Excel import confirmation always create `DRAFT` versions; drafts remain invisible to teachers and students until explicitly published.
- **Pessimistic-Locked Atomic Publishing:** `TimetableVersionJpaRepository.findByIdForUpdate` prevents concurrent conflicting publishes for the same section and effective date range.
- **Phase 7 Attendance Foundation:** `timetable_entries` records immutable `id`, `timetable_version_id`, `subject_id`, `faculty_assignment_id`, `classroom_id`, `start_time`, and `end_time` so Phase 7 attendance sessions can bind directly to published class slots.
