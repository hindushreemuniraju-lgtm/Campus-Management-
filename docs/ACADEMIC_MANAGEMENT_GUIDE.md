# SmartCampus — Academic Management Guide

`AdminAcademicController` (`/api/v1/admin/*`) manages the five foundational academic entities created in Phase 3:

1. **Departments (`departments`):** Unique uppercase `DepartmentCode`, name, active flag.
2. **Academic Years (`academic_years`):** Unique `yearLabel`, validated `AcademicPeriod(startDate, endDate)` (`startDate < endDate`).
3. **Semesters (`semesters`):** Linked to `AcademicYearEntity`, `semesterNumber` `1..12`, unique `(academic_year_id, semester_number)`.
4. **Sections (`sections`):** Linked to `DepartmentEntity` and `SemesterEntity`, uppercase section name, unique `(department_id, semester_id, section_name)`.
5. **Subjects (`subjects`):** Unique `SubjectCode`, name, `credits` (`0..10`), `SubjectType` (`THEORY`, `LAB`, `ELECTIVE`, `PROJECT`).

## Safety & Audit Rules

- Duplicate codes or combinations return `409 Conflict` with structured `ApiError`.
- Existing records referenced by historical enrollments or assignments are **deactivated** (`active = false`) rather than deleted.
- Every creation and update emits an entry in `authentication_audit_logs` via `AuthAuditService`.
