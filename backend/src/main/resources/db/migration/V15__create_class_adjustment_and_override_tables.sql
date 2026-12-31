CREATE TABLE class_adjustment_policies (
    id UUID PRIMARY KEY,
    approval_mode VARCHAR(40) NOT NULL DEFAULT 'MUTUAL_ONLY',
    allow_cross_section_exchange BOOLEAN NOT NULL DEFAULT FALSE,
    expiry_hours_before_class INTEGER NOT NULL DEFAULT 1,
    updated_by VARCHAR(64),
    updated_at TIMESTAMPTZ NOT NULL
);

INSERT INTO class_adjustment_policies (id, approval_mode, allow_cross_section_exchange, expiry_hours_before_class, updated_by, updated_at)
VALUES ('00000000-0000-0000-0000-000000000651', 'MUTUAL_ONLY', FALSE, 1, 'SYSTEM', CURRENT_TIMESTAMP);

CREATE TABLE academic_calendar_holidays (
    id UUID PRIMARY KEY,
    holiday_date DATE NOT NULL UNIQUE,
    title VARCHAR(160) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE class_adjustment_requests (
    id UUID PRIMARY KEY,
    adjustment_type VARCHAR(40) NOT NULL,
    request_status VARCHAR(30) NOT NULL,
    approval_mode VARCHAR(40) NOT NULL,
    requesting_teacher_id UUID NOT NULL REFERENCES teachers(id),
    receiving_teacher_id UUID NOT NULL REFERENCES teachers(id),
    source_entry_id UUID NOT NULL REFERENCES timetable_entries(id),
    source_date DATE NOT NULL,
    target_entry_id UUID REFERENCES timetable_entries(id),
    target_date DATE,
    proposed_period_id UUID REFERENCES period_configurations(id),
    proposed_subject_id UUID REFERENCES subjects(id),
    proposed_classroom_id UUID REFERENCES classrooms(id),
    span_periods INTEGER NOT NULL DEFAULT 1,
    reason TEXT NOT NULL,
    requesting_consented BOOLEAN NOT NULL DEFAULT TRUE,
    receiving_consented BOOLEAN NOT NULL DEFAULT FALSE,
    admin_approved BOOLEAN NOT NULL DEFAULT FALSE,
    admin_reviewed_by VARCHAR(64),
    admin_reviewed_at TIMESTAMPTZ,
    admin_directed BOOLEAN NOT NULL DEFAULT FALSE,
    decision_note TEXT,
    conflict_reason TEXT,
    expires_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_adj_req_status_date ON class_adjustment_requests (request_status, source_date);
CREATE INDEX idx_adj_req_requesting ON class_adjustment_requests (requesting_teacher_id, created_at DESC);
CREATE INDEX idx_adj_req_receiving ON class_adjustment_requests (receiving_teacher_id, created_at DESC);

CREATE TABLE timetable_date_overrides (
    id UUID PRIMARY KEY,
    adjustment_request_id UUID NOT NULL REFERENCES class_adjustment_requests(id),
    original_entry_id UUID NOT NULL REFERENCES timetable_entries(id),
    override_date DATE NOT NULL,
    override_type VARCHAR(40) NOT NULL,
    effective_teacher_id UUID NOT NULL REFERENCES teachers(id),
    effective_subject_id UUID NOT NULL REFERENCES subjects(id),
    effective_faculty_assignment_id UUID REFERENCES faculty_assignments(id),
    effective_period_id UUID NOT NULL REFERENCES period_configurations(id),
    effective_classroom_id UUID NOT NULL REFERENCES classrooms(id),
    effective_start_time TIME NOT NULL,
    effective_end_time TIME NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX uq_active_timetable_date_override
    ON timetable_date_overrides (original_entry_id, override_date)
    WHERE active = TRUE;

CREATE INDEX idx_override_date_teacher ON timetable_date_overrides (override_date, effective_teacher_id)
    WHERE active = TRUE;
