-- Phase 6: Timetable Management, Classrooms, Periods, Versioning, Entries, and Upload Batches

CREATE TABLE classrooms (
    id UUID PRIMARY KEY,
    room_code VARCHAR(20) NOT NULL UNIQUE,
    room_name VARCHAR(120) NOT NULL,
    building VARCHAR(80) NOT NULL,
    room_type VARCHAR(30) NOT NULL,
    capacity INTEGER NOT NULL CHECK (capacity > 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_classroom_room_type CHECK (room_type IN ('CLASSROOM', 'LABORATORY', 'SEMINAR_HALL'))
);

CREATE TABLE period_configurations (
    id UUID PRIMARY KEY,
    period_number INTEGER NOT NULL UNIQUE CHECK (period_number > 0),
    label VARCHAR(60) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    period_type VARCHAR(20) NOT NULL,
    display_order INTEGER NOT NULL CHECK (display_order > 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_period_time_range CHECK (end_time > start_time),
    CONSTRAINT chk_period_type CHECK (period_type IN ('TEACHING', 'BREAK'))
);

CREATE TABLE timetable_versions (
    id UUID PRIMARY KEY,
    academic_year_id UUID NOT NULL REFERENCES academic_years(id),
    semester_id UUID NOT NULL REFERENCES semesters(id),
    department_id UUID NOT NULL REFERENCES departments(id),
    section_id UUID NOT NULL REFERENCES sections(id),
    version_number INTEGER NOT NULL CHECK (version_number > 0),
    effective_from DATE NOT NULL,
    effective_to DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_by VARCHAR(64) NOT NULL,
    published_by VARCHAR(64),
    published_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_timetable_section_version UNIQUE (section_id, academic_year_id, version_number),
    CONSTRAINT chk_timetable_effective_dates CHECK (effective_to >= effective_from),
    CONSTRAINT chk_timetable_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);

CREATE TABLE timetable_entries (
    id UUID PRIMARY KEY,
    timetable_version_id UUID NOT NULL REFERENCES timetable_versions(id) ON DELETE CASCADE,
    day_of_week VARCHAR(15) NOT NULL,
    period_id UUID NOT NULL REFERENCES period_configurations(id),
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    subject_id UUID NOT NULL REFERENCES subjects(id),
    faculty_assignment_id UUID NOT NULL REFERENCES faculty_assignments(id),
    classroom_id UUID NOT NULL REFERENCES classrooms(id),
    class_type VARCHAR(20) NOT NULL,
    notes VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_entry_time_range CHECK (end_time > start_time),
    CONSTRAINT chk_entry_day CHECK (day_of_week IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY')),
    CONSTRAINT chk_entry_class_type CHECK (class_type IN ('LECTURE', 'LAB', 'TUTORIAL')),
    CONSTRAINT uq_timetable_entry_slot UNIQUE (timetable_version_id, day_of_week, period_id)
);

CREATE TABLE timetable_upload_batches (
    id UUID PRIMARY KEY,
    original_filename VARCHAR(255) NOT NULL,
    uploaded_by VARCHAR(64) NOT NULL,
    uploaded_at TIMESTAMPTZ NOT NULL,
    total_rows INTEGER NOT NULL CHECK (total_rows >= 0),
    valid_rows INTEGER NOT NULL CHECK (valid_rows >= 0),
    invalid_rows INTEGER NOT NULL CHECK (invalid_rows >= 0),
    batch_status VARCHAR(30) NOT NULL,
    validation_summary TEXT,
    timetable_version_id UUID REFERENCES timetable_versions(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_timetable_batch_status CHECK (batch_status IN ('PREVIEWED', 'CONFIRMED', 'FAILED'))
);

CREATE INDEX idx_timetable_versions_section_status ON timetable_versions(section_id, status);
CREATE INDEX idx_timetable_versions_status_dates ON timetable_versions(status, effective_from, effective_to);
CREATE INDEX idx_timetable_entries_version_day ON timetable_entries(timetable_version_id, day_of_week);
CREATE INDEX idx_timetable_entries_assignment ON timetable_entries(faculty_assignment_id);
CREATE INDEX idx_timetable_entries_classroom ON timetable_entries(classroom_id);
CREATE INDEX idx_timetable_upload_batches_uploaded_at ON timetable_upload_batches(uploaded_at DESC);
