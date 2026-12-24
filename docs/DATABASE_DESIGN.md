# SmartCampus — Database Design (Planned 30-Table Schema)

> **Phase 1 Scope:** Only `V1__init_baseline.sql` (`system_metadata`) is applied in Phase 1 to verify Flyway + PostgreSQL connectivity. All 30 domain tables below are planned for Phase 3+.

## 1. Design Principles
- **Identifiers:** Surrogate `BIGSERIAL` / `UUID` internal immutable primary keys; `USN` (`VARCHAR(20) UNIQUE`) as the student-facing identifier.
- **Timestamps:** All timestamps stored in UTC as `TIMESTAMPTZ`.
- **Historical Integrity:** `student_enrollments` preserves semester/section history across academic years.

## 2. Mermaid Entity-Relationship Diagram

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : assigned_to
    users ||--o| students : profile
    users ||--o| teachers : profile
    students ||--o{ student_parents : linked
    parents ||--o{ student_parents : guardian_of
    departments ||--o{ subjects : offers
    departments ||--o{ student_enrollments : belongs_to
    academic_years ||--o{ semesters : contains
    semesters ||--o{ sections : contains
    students ||--o{ student_enrollments : enrolled_in
    sections ||--o{ student_enrollments : has
    teachers ||--o{ faculty_assignments : teaches
    subjects ||--o{ faculty_assignments : assigned
    sections ||--o{ faculty_assignments : for_section
    timetable_versions ||--o{ timetable_entries : contains
    timetable_entries }o--|| classrooms : uses
    timetable_entries ||--o{ class_sessions : generates
    class_sessions ||--o| attendance_submissions : has
    attendance_submissions ||--o{ attendance_records : contains
    attendance_records ||--o{ attendance_correction_requests : targets
    attendance_records ||--o{ attendance_audit_logs : audited_by
    examinations ||--o{ marks : records
    students ||--o{ marks : earns
    notification_outbox ||--o{ notification_logs : produces
```

## 3. Planned Tables Summary (30 Tables)

| # | Table | Purpose | Key Constraints & Indexes |
|---|---|---|---|
| 1 | `users` | Core login accounts | `PK(id)`, `UNIQUE(username)`, `CHECK(status IN ('PENDING','ACTIVE','LOCKED','DISABLED'))` |
| 2 | `roles` | System roles (`STUDENT`, `TEACHER`, `ADMIN`) | `PK(id)`, `UNIQUE(name)` |
| 3 | `user_roles` | M:N mapping between users and roles | `PK(user_id, role_id)`, `FK(user_id)`, `FK(role_id)` |
| 4 | `students` | Student profile & immutable USN | `PK(id)`, `UNIQUE(usn)`, `FK(user_id)`, `INDEX(usn)` |
| 5 | `teachers` | Faculty profile & contact number | `PK(id)`, `UNIQUE(faculty_code)`, `FK(user_id)`, `FK(department_id)` |
| 6 | `parents` | Parent/guardian contact & WhatsApp consent | `PK(id)`, `INDEX(mobile_number)`, `consent_given BOOLEAN NOT NULL` |
| 7 | `student_parents` | M:N student-guardian relationship | `PK(student_id, parent_id)`, `FK(student_id)`, `FK(parent_id)` |
| 8 | `departments` | Academic departments (CSE, ECE, etc.) | `PK(id)`, `UNIQUE(code)` |
| 9 | `academic_years` | Academic year definitions (e.g., 2026-27) | `PK(id)`, `UNIQUE(label)` |
| 10 | `semesters` | Semesters within academic years | `PK(id)`, `FK(academic_year_id)`, `UNIQUE(academic_year_id, number)` |
| 11 | `sections` | Class sections (A, B, C) per dept/sem | `PK(id)`, `FK(department_id)`, `FK(semester_id)` |
| 12 | `subjects` | Course subjects & credits | `PK(id)`, `UNIQUE(code)`, `FK(department_id)` |
| 13 | `student_enrollments` | Historical student-section-semester mapping | `PK(id)`, `FK(student_id)`, `FK(section_id)`, `UNIQUE(student_id, semester_id)` |
| 14 | `faculty_assignments` | Assigns teacher to subject + section | `PK(id)`, `FK(teacher_id)`, `FK(subject_id)`, `FK(section_id)` |
| 15 | `classrooms` | Physical rooms and labs | `PK(id)`, `UNIQUE(room_code)` |
| 16 | `timetable_versions` | Versioned timetables with effective dates | `PK(id)`, `FK(section_id)`, `CHECK(effective_from <= effective_to)` |
| 17 | `timetable_entries` | Day/period/time/subject/room slots | `PK(id)`, `FK(version_id)`, `FK(classroom_id)`, `CHECK(start_time < end_time)` |
| 18 | `class_sessions` | Concrete dated class occurrences | `PK(id)`, `FK(timetable_entry_id)`, `INDEX(session_date)` |
| 19 | `attendance_submissions` | Submission header with UTC `submitted_at` & `lock_at` | `PK(id)`, `UNIQUE(class_session_id)`, `CHECK(lock_at = submitted_at + INTERVAL '24 hours')` |
| 20 | `attendance_records` | Per-student `PRESENT`/`ABSENT` status | `PK(id)`, `UNIQUE(submission_id, student_id)`, `CHECK(status IN ('PRESENT','ABSENT'))` |
| 21 | `attendance_correction_requests` | Student correction requests | `PK(id)`, `FK(attendance_record_id)`, `FK(student_id)` |
| 22 | `attendance_audit_logs` | Append-only audit of attendance changes | `PK(id)`, `FK(attendance_record_id)`, `FK(actor_user_id)` |
| 23 | `examinations` | Internal test definitions | `PK(id)`, `FK(subject_id)`, `FK(section_id)`, `CHECK(max_marks > 0)` |
| 24 | `marks` | Student marks (`is_absent` distinct from `0`) | `PK(id)`, `UNIQUE(exam_id, student_id)`, `CHECK(obtained_marks >= 0)` |
| 25 | `notification_outbox` | Transactional outbox for WhatsApp messages | `PK(id)`, `UNIQUE(idempotency_key)`, `INDEX(status, next_retry_at)` |
| 26 | `notification_logs` | Delivery receipts & provider responses | `PK(id)`, `FK(outbox_id)`, `INDEX(created_at)` |
| 27 | `audit_logs` | System-wide security & admin audit trail | `PK(id)`, `INDEX(actor_user_id, created_at)` |
| 28 | `holidays` | Institutional holidays excluded from attendance | `PK(id)`, `UNIQUE(holiday_date)` |
| 29 | `announcements` | Campus/department announcements | `PK(id)`, `FK(author_user_id)`, `INDEX(published_at)` |
| 30 | `study_materials` | Subject study material metadata & links | `PK(id)`, `FK(subject_id)`, `FK(uploaded_by)` |
