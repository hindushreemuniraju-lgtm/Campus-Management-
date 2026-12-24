-- =============================================================================
-- SmartCampus Phase 3 — V5: Academic Lookup & Foreign-Key Indexes
-- Unique constraints already create B-tree indexes on usn, faculty_id, codes, email.
-- =============================================================================

CREATE INDEX idx_students_status_usn
    ON students (student_status, usn);

CREATE INDEX idx_teachers_dept_status
    ON teachers (department_id, teacher_status);

CREATE INDEX idx_enrollments_section_active
    ON student_enrollments (section_id, active);

CREATE INDEX idx_enrollments_year_dept
    ON student_enrollments (academic_year_id, department_id);

CREATE INDEX idx_assignments_teacher_active
    ON faculty_assignments (teacher_id, active);

CREATE INDEX idx_assignments_section_year
    ON faculty_assignments (section_id, academic_year_id);

CREATE INDEX idx_student_parents_parent
    ON student_parents (parent_id);
