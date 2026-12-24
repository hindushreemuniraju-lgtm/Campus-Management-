-- =============================================================================
-- SmartCampus Phase 3 — V2: Core Academic Structure
-- Tables: departments, academic_years, semesters, sections, subjects
-- =============================================================================

CREATE TABLE departments (
    id              UUID         PRIMARY KEY,
    department_code VARCHAR(10)  NOT NULL,
    department_name VARCHAR(120) NOT NULL,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_departments_code UNIQUE (department_code)
);

CREATE TABLE academic_years (
    id         UUID        PRIMARY KEY,
    year_label VARCHAR(20) NOT NULL,
    start_date DATE        NOT NULL,
    end_date   DATE        NOT NULL,
    active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version    BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_academic_years_label UNIQUE (year_label),
    CONSTRAINT chk_academic_years_dates CHECK (end_date > start_date)
);

CREATE TABLE semesters (
    id               UUID        PRIMARY KEY,
    academic_year_id UUID        NOT NULL,
    semester_number  SMALLINT    NOT NULL,
    start_date       DATE        NOT NULL,
    end_date         DATE        NOT NULL,
    active           BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version          BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT fk_semesters_academic_year
        FOREIGN KEY (academic_year_id) REFERENCES academic_years (id) ON DELETE RESTRICT,
    CONSTRAINT uq_semesters_year_number UNIQUE (academic_year_id, semester_number),
    CONSTRAINT chk_semesters_number CHECK (semester_number >= 1),
    CONSTRAINT chk_semesters_dates CHECK (end_date > start_date)
);

CREATE TABLE sections (
    id            UUID        PRIMARY KEY,
    department_id UUID        NOT NULL,
    semester_id   UUID        NOT NULL,
    section_name  VARCHAR(10) NOT NULL,
    active        BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version       BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT fk_sections_department
        FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sections_semester
        FOREIGN KEY (semester_id) REFERENCES semesters (id) ON DELETE RESTRICT,
    CONSTRAINT uq_sections_dept_sem_name UNIQUE (department_id, semester_id, section_name)
);

CREATE TABLE subjects (
    id           UUID         PRIMARY KEY,
    subject_code VARCHAR(12)  NOT NULL,
    subject_name VARCHAR(150) NOT NULL,
    credits      SMALLINT     NOT NULL,
    subject_type VARCHAR(20)  NOT NULL,
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_subjects_code UNIQUE (subject_code),
    CONSTRAINT chk_subjects_credits CHECK (credits >= 0 AND credits <= 10),
    CONSTRAINT chk_subjects_type CHECK (subject_type IN ('THEORY', 'LABORATORY', 'PROJECT', 'ELECTIVE'))
);
