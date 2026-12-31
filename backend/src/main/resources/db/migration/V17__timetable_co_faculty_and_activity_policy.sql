-- Intelligent Timetable Mapping Enhancement:
-- 1. Multi-faculty support for laboratory/project slots (timetable_entry_faculty)
-- 2. Academic activity types: TUTORIAL, COUNSELING, DEPARTMENT_ACTIVITY, COMMUNITY_PROJECT
-- 3. Policy-gated, admin-confirmed faculty exemption for permitted activities
-- 4. Multi-period block timing preservation (span_group_id, block_start_time, block_end_time)
-- 5. Import entry co-faculty & explicit confirmation metadata
-- Additive migration only; preserves all existing records.

ALTER TABLE timetable_entries DROP CONSTRAINT IF EXISTS chk_entry_class_type;
ALTER TABLE timetable_entries ADD CONSTRAINT chk_entry_class_type
    CHECK (class_type IN ('LECTURE', 'LAB', 'TUTORIAL', 'COUNSELING', 'DEPARTMENT_ACTIVITY', 'COMMUNITY_PROJECT'));

ALTER TABLE timetable_entries ALTER COLUMN faculty_assignment_id DROP NOT NULL;

ALTER TABLE timetable_entries
    ADD COLUMN faculty_exempt_confirmed_by VARCHAR(64),
    ADD COLUMN faculty_exempt_confirmed_at TIMESTAMPTZ,
    ADD COLUMN span_group_id UUID,
    ADD COLUMN block_start_time TIME,
    ADD COLUMN block_end_time TIME;

ALTER TABLE timetable_entries ADD CONSTRAINT chk_entry_faculty_or_confirmed_activity
    CHECK (
        faculty_assignment_id IS NOT NULL
        OR (
            faculty_exempt_confirmed_by IS NOT NULL
            AND class_type IN ('TUTORIAL', 'COUNSELING', 'DEPARTMENT_ACTIVITY', 'COMMUNITY_PROJECT')
        )
    );

CREATE TABLE timetable_entry_faculty (
    id UUID PRIMARY KEY,
    timetable_entry_id UUID NOT NULL REFERENCES timetable_entries(id) ON DELETE CASCADE,
    faculty_assignment_id UUID NOT NULL REFERENCES faculty_assignments(id),
    display_order INTEGER NOT NULL DEFAULT 1,
    CONSTRAINT uq_timetable_entry_faculty UNIQUE (timetable_entry_id, faculty_assignment_id)
);

CREATE INDEX idx_timetable_entry_faculty_entry ON timetable_entry_faculty(timetable_entry_id);
CREATE INDEX idx_timetable_entry_faculty_assign ON timetable_entry_faculty(faculty_assignment_id);

CREATE TABLE timetable_activity_policies (
    class_type VARCHAR(30) PRIMARY KEY,
    allow_without_faculty BOOLEAN NOT NULL,
    requires_admin_confirmation BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(255),
    updated_by VARCHAR(64),
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_activity_policy_type
        CHECK (class_type IN ('LECTURE', 'LAB', 'TUTORIAL', 'COUNSELING', 'DEPARTMENT_ACTIVITY', 'COMMUNITY_PROJECT')),
    CONSTRAINT chk_core_teaching_requires_faculty
        CHECK (class_type NOT IN ('LECTURE', 'LAB') OR allow_without_faculty = FALSE)
);

INSERT INTO timetable_activity_policies (class_type, allow_without_faculty, requires_admin_confirmation, description, updated_by, updated_at)
VALUES
    ('LECTURE', FALSE, TRUE, 'Core lectures always require an assigned faculty member.', 'SYSTEM', NOW()),
    ('LAB', FALSE, TRUE, 'Laboratory sessions always require at least one assigned faculty member.', 'SYSTEM', NOW()),
    ('TUTORIAL', TRUE, TRUE, 'Tutorials may omit faculty only with explicit administrator confirmation.', 'SYSTEM', NOW()),
    ('COUNSELING', TRUE, TRUE, 'Student counseling sessions may omit faculty only with explicit administrator confirmation.', 'SYSTEM', NOW()),
    ('DEPARTMENT_ACTIVITY', TRUE, TRUE, 'Department activities may omit faculty only with explicit administrator confirmation.', 'SYSTEM', NOW()),
    ('COMMUNITY_PROJECT', TRUE, TRUE, 'Community project sessions may omit faculty only with explicit administrator confirmation.', 'SYSTEM', NOW())
ON CONFLICT (class_type) DO NOTHING;

ALTER TABLE timetable_import_entries
    ADD COLUMN additional_faculty_assignment_ids_json TEXT,
    ADD COLUMN faculty_exempt_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN faculty_exempt_confirmed_by VARCHAR(64),
    ADD COLUMN period_timing_confirmed BOOLEAN NOT NULL DEFAULT FALSE;
