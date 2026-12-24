-- Phase 6.1: Intelligent Timetable Import (PDF, Image, Screenshot, OCR & Aliases)

CREATE TABLE timetable_import_jobs (
    id UUID PRIMARY KEY,
    original_filename VARCHAR(255) NOT NULL,
    detected_mime_type VARCHAR(100) NOT NULL,
    source_format VARCHAR(20) NOT NULL,
    file_size_bytes BIGINT NOT NULL CHECK (file_size_bytes > 0),
    file_sha256 VARCHAR(64) NOT NULL,
    temp_storage_key VARCHAR(255),
    page_count INTEGER NOT NULL DEFAULT 1 CHECK (page_count >= 1),
    selected_pages VARCHAR(64),
    academic_year_id UUID REFERENCES academic_years(id),
    department_id UUID REFERENCES departments(id),
    semester_id UUID REFERENCES semesters(id),
    section_id UUID REFERENCES sections(id),
    effective_from DATE,
    effective_to DATE,
    extracted_institution_name VARCHAR(200),
    extracted_metadata_json TEXT,
    extraction_method VARCHAR(40),
    job_status VARCHAR(30) NOT NULL,
    progress_percent INTEGER NOT NULL DEFAULT 0 CHECK (progress_percent >= 0 AND progress_percent <= 100),
    error_code VARCHAR(60),
    error_message TEXT,
    warnings_json TEXT,
    timetable_version_id UUID REFERENCES timetable_versions(id),
    created_by VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_import_source_format CHECK (source_format IN ('PDF', 'PNG', 'JPEG', 'WEBP', 'XLSX', 'CSV')),
    CONSTRAINT chk_import_job_status CHECK (job_status IN (
        'UPLOADED', 'PROCESSING', 'REVIEW_REQUIRED', 'READY_TO_PUBLISH',
        'FAILED', 'PUBLISHED', 'CANCELLED', 'EXPIRED'
    ))
);

CREATE TABLE timetable_import_entries (
    id UUID PRIMARY KEY,
    import_job_id UUID NOT NULL REFERENCES timetable_import_jobs(id) ON DELETE CASCADE,
    row_index INTEGER NOT NULL CHECK (row_index >= 0),
    page_number INTEGER NOT NULL DEFAULT 1 CHECK (page_number >= 1),
    raw_day_text VARCHAR(60),
    raw_period_text VARCHAR(60),
    raw_time_text VARCHAR(80),
    raw_subject_text VARCHAR(160),
    raw_faculty_text VARCHAR(160),
    raw_room_text VARCHAR(100),
    raw_class_type_text VARCHAR(60),
    raw_batch_text VARCHAR(60),
    day_of_week VARCHAR(15),
    period_id UUID REFERENCES period_configurations(id),
    start_time TIME,
    end_time TIME,
    subject_id UUID REFERENCES subjects(id),
    faculty_assignment_id UUID REFERENCES faculty_assignments(id),
    classroom_id UUID REFERENCES classrooms(id),
    class_type VARCHAR(20),
    is_break BOOLEAN NOT NULL DEFAULT FALSE,
    span_periods INTEGER NOT NULL DEFAULT 1 CHECK (span_periods >= 1),
    match_status VARCHAR(30) NOT NULL,
    confidence_note VARCHAR(255),
    validation_errors_json TEXT,
    resolved_by_admin BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_import_entry_match_status CHECK (match_status IN (
        'EXACT_MATCH', 'SUGGESTED_MATCH', 'UNRECOGNIZED',
        'MISSING_REQUIRED', 'CONFLICT', 'BREAK_IGNORED'
    ))
);

CREATE TABLE timetable_aliases (
    id UUID PRIMARY KEY,
    alias_type VARCHAR(20) NOT NULL,
    alias_text VARCHAR(120) NOT NULL,
    normalized_alias VARCHAR(120) NOT NULL,
    target_id UUID NOT NULL,
    target_label VARCHAR(160) NOT NULL,
    department_id UUID REFERENCES departments(id),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_timetable_alias_type CHECK (alias_type IN ('SUBJECT', 'FACULTY', 'CLASSROOM', 'DAY')),
    CONSTRAINT uq_timetable_alias UNIQUE (alias_type, normalized_alias, department_id)
);

CREATE INDEX idx_timetable_import_jobs_status_expires ON timetable_import_jobs(job_status, expires_at);
CREATE INDEX idx_timetable_import_jobs_created_by ON timetable_import_jobs(created_by, created_at DESC);
CREATE INDEX idx_timetable_import_entries_job ON timetable_import_entries(import_job_id, row_index);
CREATE INDEX idx_timetable_aliases_lookup ON timetable_aliases(alias_type, normalized_alias, active);
