-- =============================================================================
-- SmartCampus Phase 4 — V7: Bulk Student Import Batches & Preview Rows
-- =============================================================================

CREATE TABLE student_import_batches (
    id                  UUID         PRIMARY KEY,
    uploaded_by_user_id UUID         NOT NULL,
    filename            VARCHAR(200) NOT NULL,
    total_rows          INTEGER      NOT NULL,
    valid_rows          INTEGER      NOT NULL,
    invalid_rows        INTEGER      NOT NULL,
    status              VARCHAR(30)  NOT NULL,
    expires_at          TIMESTAMPTZ  NOT NULL,
    committed_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version             BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT fk_import_batch_user FOREIGN KEY (uploaded_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_import_batch_status CHECK (status IN ('PREVIEW', 'COMMITTED', 'EXPIRED', 'FAILED'))
);

CREATE TABLE student_import_rows (
    id                      UUID         PRIMARY KEY,
    batch_id                UUID         NOT NULL,
    row_number              INTEGER      NOT NULL,
    usn                     VARCHAR(30),
    first_name              VARCHAR(100),
    last_name               VARCHAR(100),
    date_of_birth           DATE,
    department_code         VARCHAR(20),
    academic_year_label     VARCHAR(30),
    semester_number         INTEGER,
    section_name            VARCHAR(20),
    student_email           VARCHAR(160),
    student_mobile          VARCHAR(30),
    parent_name             VARCHAR(160),
    parent_mobile           VARCHAR(30),
    parent_relationship     VARCHAR(30),
    parent_consent          BOOLEAN      NOT NULL DEFAULT FALSE,
    valid                   BOOLEAN      NOT NULL,
    error_message           VARCHAR(500),
    CONSTRAINT fk_import_row_batch FOREIGN KEY (batch_id) REFERENCES student_import_batches (id) ON DELETE CASCADE
);

CREATE INDEX idx_import_rows_batch_valid ON student_import_rows (batch_id, valid, row_number);
