-- Phase 11: Justified composite indexes for student absence filtering, marks history, and import job polling

CREATE INDEX IF NOT EXISTS idx_att_records_student_status
    ON attendance_records(student_id, current_status);

CREATE INDEX IF NOT EXISTS idx_assessment_marks_student_status
    ON assessment_marks(student_id, result_status);

CREATE INDEX IF NOT EXISTS idx_import_jobs_creator_status_created
    ON timetable_import_jobs(created_by, job_status, created_at DESC);
