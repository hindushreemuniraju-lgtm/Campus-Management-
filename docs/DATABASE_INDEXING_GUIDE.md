# SmartCampus — Database Indexing Guide

- **Unique Indexes (Automatic):** `uq_departments_code`, `uq_academic_years_label`, `uq_subjects_code`, `uq_students_usn`, `uq_students_email`, `uq_teachers_faculty_id`, `uq_teachers_email`.
- **Partial Unique Index (`V4`):** `uq_student_enrollments_one_active ON student_enrollments (student_id) WHERE active = TRUE` — enforces one active enrollment per student while allowing unlimited historical enrollments.
- **Composite Indexes (`V5`):** `idx_students_status_usn`, `idx_teachers_dept_status`, `idx_enrollments_section_active`, `idx_enrollments_year_dept`, `idx_assignments_teacher_active`, `idx_assignments_section_year`, `idx_student_parents_parent`.
- **Tradeoff:** Indexes speed up `WHERE` / `JOIN` / `ORDER BY` B-tree lookups at the cost of extra write amplification on `INSERT`/`UPDATE`.
