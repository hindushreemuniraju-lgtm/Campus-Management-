-- =============================================================================
-- SmartCampus Phase 3 — V4: Student Enrollments & Faculty Assignments
-- Preserves historical enrollments while enforcing at most one active enrollment.
-- =============================================================================

CREATE TABLE student_enrollments (
    id               UUID        PRIMARY KEY,
    student_id       UUID        NOT NULL,
    department_id    UUID        NOT NULL,
    academic_year_id UUID        NOT NULL,
    semester_id      UUID        NOT NULL,
    section_id       UUID        NOT NULL,
    enrolled_on      DATE        NOT NULL,
    ended_on         DATE,
    active           BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version          BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT fk_enrollments_student
        FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE RESTRICT,
    CONSTRAINT fk_enrollments_department
        FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_enrollments_academic_year
        FOREIGN KEY (academic_year_id) REFERENCES academic_years (id) ON DELETE RESTRICT,
    CONSTRAINT fk_enrollments_semester
        FOREIGN KEY (semester_id) REFERENCES semesters (id) ON DELETE RESTRICT,
    CONSTRAINT fk_enrollments_section
        FOREIGN KEY (section_id) REFERENCES sections (id) ON DELETE RESTRICT,
    CONSTRAINT uq_student_enrollments_student_semester UNIQUE (student_id, semester_id),
    CONSTRAINT chk_enrollments_dates CHECK (ended_on IS NULL OR ended_on >= enrolled_on)
);

-- Partial unique index: at most ONE active enrollment per student at any time
CREATE UNIQUE INDEX uq_student_enrollments_one_active
    ON student_enrollments (student_id)
    WHERE active = TRUE;

CREATE TABLE faculty_assignments (
    id               UUID        PRIMARY KEY,
    teacher_id       UUID        NOT NULL,
    subject_id       UUID        NOT NULL,
    department_id    UUID        NOT NULL,
    section_id       UUID        NOT NULL,
    academic_year_id UUID        NOT NULL,
    effective_from   DATE        NOT NULL,
    effective_to     DATE,
    active           BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version          BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT fk_assignments_teacher
        FOREIGN KEY (teacher_id) REFERENCES teachers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_assignments_subject
        FOREIGN KEY (subject_id) REFERENCES subjects (id) ON DELETE RESTRICT,
    CONSTRAINT fk_assignments_department
        FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_assignments_section
        FOREIGN KEY (section_id) REFERENCES sections (id) ON DELETE RESTRICT,
    CONSTRAINT fk_assignments_academic_year
        FOREIGN KEY (academic_year_id) REFERENCES academic_years (id) ON DELETE RESTRICT,
    CONSTRAINT uq_faculty_assignments_scope
        UNIQUE (teacher_id, subject_id, section_id, academic_year_id),
    CONSTRAINT chk_assignments_dates CHECK (effective_to IS NULL OR effective_to >= effective_from)
);
