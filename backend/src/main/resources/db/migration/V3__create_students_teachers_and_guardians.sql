-- =============================================================================
-- SmartCampus Phase 3 — V3: Students, Teachers, Parents & Guardians
-- Passwords/auth credentials are intentionally excluded from these tables.
-- =============================================================================

CREATE TABLE students (
    id             UUID         PRIMARY KEY,
    usn            VARCHAR(20)  NOT NULL,
    first_name     VARCHAR(80)  NOT NULL,
    last_name      VARCHAR(80)  NOT NULL,
    date_of_birth  DATE         NOT NULL,
    email          VARCHAR(160) NOT NULL,
    mobile_number  VARCHAR(20)  NOT NULL,
    student_status VARCHAR(20)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_students_usn UNIQUE (usn),
    CONSTRAINT uq_students_email UNIQUE (email),
    CONSTRAINT chk_students_dob CHECK (date_of_birth <= CURRENT_DATE),
    CONSTRAINT chk_students_status CHECK (student_status IN ('ACTIVE', 'ON_LEAVE', 'GRADUATED', 'SUSPENDED'))
);

CREATE TABLE teachers (
    id             UUID         PRIMARY KEY,
    faculty_id     VARCHAR(20)  NOT NULL,
    first_name     VARCHAR(80)  NOT NULL,
    last_name      VARCHAR(80)  NOT NULL,
    email          VARCHAR(160) NOT NULL,
    mobile_number  VARCHAR(20)  NOT NULL,
    department_id  UUID         NOT NULL,
    designation    VARCHAR(100) NOT NULL,
    teacher_status VARCHAR(20)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT fk_teachers_department
        FOREIGN KEY (department_id) REFERENCES departments (id) ON DELETE RESTRICT,
    CONSTRAINT uq_teachers_faculty_id UNIQUE (faculty_id),
    CONSTRAINT uq_teachers_email UNIQUE (email),
    CONSTRAINT chk_teachers_status CHECK (teacher_status IN ('ACTIVE', 'ON_LEAVE', 'INACTIVE'))
);

CREATE TABLE parents (
    id                     UUID         PRIMARY KEY,
    full_name              VARCHAR(160) NOT NULL,
    mobile_number          VARCHAR(20)  NOT NULL,
    whatsapp_consent_given BOOLEAN      NOT NULL DEFAULT FALSE,
    consent_updated_at     TIMESTAMPTZ,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version                BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE student_parents (
    id                UUID        PRIMARY KEY,
    student_id        UUID        NOT NULL,
    parent_id         UUID        NOT NULL,
    relationship_type VARCHAR(30) NOT NULL,
    primary_contact   BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_student_parents_student
        FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE RESTRICT,
    CONSTRAINT fk_student_parents_parent
        FOREIGN KEY (parent_id) REFERENCES parents (id) ON DELETE RESTRICT,
    CONSTRAINT uq_student_parents_pair UNIQUE (student_id, parent_id)
);
