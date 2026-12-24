# SmartCampus — Faculty Assignment Guide

`AdminAssignmentController` (`/api/v1/admin/faculty-assignments`) connects active teachers to subjects and sections via `FacultyAssignmentEntity`.

## Validation Rules

1. **Teacher Eligibility:** Teacher must exist and have `TeacherStatus.ACTIVE`.
2. **Subject & Section Validity:** Both subject and section must exist and be active (`active = true`).
3. **Duplicate Prevention:** `existsByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId` rejects duplicate assignments with `409 Conflict`.
4. **Historical Preservation:** `PATCH /api/v1/admin/faculty-assignments/{id}/deactivate` sets `active = false` and records `effectiveTo = LocalDate.now(clock)` so historical records and future attendance links remain intact.
