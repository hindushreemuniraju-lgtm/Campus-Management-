# SmartCampus — Timetable Database Design (Flyway V8)

```mermaid
erDiagram
    classrooms ||--o{ timetable_entries : "hosts"
    period_configurations ||--o{ timetable_entries : "defines_slot"
    timetable_versions ||--o{ timetable_entries : "contains"
    sections ||--o{ timetable_versions : "scheduled_for"
    academic_years ||--o{ timetable_versions : "scoped_to"
    departments ||--o{ timetable_versions : "belongs_to"
    semesters ||--o{ timetable_versions : "belongs_to"
    subjects ||--o{ timetable_entries : "teaches"
    faculty_assignments ||--o{ timetable_entries : "assigned_to"
    timetable_upload_batches }o--o| timetable_versions : "produces_draft"
```

## Tables Added in `V8__create_timetable_tables.sql`
1. **`classrooms`**: `id`, `room_code` (UNIQUE), `room_name`, `building`, `room_type` (`CLASSROOM`, `LABORATORY`, `SEMINAR_HALL`), `capacity > 0`, `active`, audit timestamps + `version`.
2. **`period_configurations`**: `id`, `period_number` (UNIQUE), `label`, `start_time`, `end_time` (`end_time > start_time`), `period_type` (`TEACHING`, `BREAK`), `display_order`, `active`, audit timestamps.
3. **`timetable_versions`**: `id`, `academic_year_id`, `semester_id`, `department_id`, `section_id`, `version_number`, `effective_from`, `effective_to`, `status` (`DRAFT`, `PUBLISHED`, `ARCHIVED`), `created_by`, `published_by`, `published_at`, `UNIQUE(section_id, academic_year_id, version_number)`.
4. **`timetable_entries`**: `id`, `timetable_version_id`, `day_of_week` (`MONDAY`..`SATURDAY`), `period_id`, `start_time`, `end_time`, `subject_id`, `faculty_assignment_id`, `classroom_id`, `class_type` (`LECTURE`, `LAB`, `TUTORIAL`), `notes`, `UNIQUE(timetable_version_id, day_of_week, period_id)`.
5. **`timetable_upload_batches`**: `id`, `original_filename`, `uploaded_by`, `uploaded_at`, `total_rows`, `valid_rows`, `invalid_rows`, `batch_status` (`PREVIEWED`, `CONFIRMED`, `FAILED`), `validation_summary`, `timetable_version_id`.
