# SmartCampus — Flyway Migration Guide

- **Migrations:**
  - `V1__init_baseline.sql` (Phase 1 baseline — untouched)
  - `V2__create_academic_structure.sql` (`departments`, `academic_years`, `semesters`, `sections`, `subjects`)
  - `V3__create_students_teachers_and_guardians.sql` (`students`, `teachers`, `parents`, `student_parents`)
  - `V4__create_enrollments_and_faculty_assignments.sql` (`student_enrollments`, partial unique index `uq_student_enrollments_one_active`, `faculty_assignments`)
  - `V5__add_academic_lookup_indexes.sql` (composite lookup indexes)
- **Forward-Only Rules:** Never edit an applied migration; checksums in `flyway_schema_history` detect tampering; `flyway.clean` remains disabled; Hibernate uses `ddl-auto: validate`.
