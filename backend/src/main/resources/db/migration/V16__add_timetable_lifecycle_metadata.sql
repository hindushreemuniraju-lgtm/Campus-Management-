-- Timetable Lifecycle Management: Archive metadata and version replacement lineage
-- Additive migration only; preserves all existing timetable, attendance, marks, and user records.

ALTER TABLE timetable_versions
    ADD COLUMN archived_by VARCHAR(64),
    ADD COLUMN archived_at TIMESTAMPTZ,
    ADD COLUMN archive_reason VARCHAR(255),
    ADD COLUMN replaces_version_id UUID REFERENCES timetable_versions(id),
    ADD COLUMN replaced_by_version_id UUID REFERENCES timetable_versions(id);

CREATE INDEX idx_timetable_versions_replaces ON timetable_versions(replaces_version_id);
CREATE INDEX idx_timetable_versions_replaced_by ON timetable_versions(replaced_by_version_id);
