-- Phase 8: Attendance Correction Requests, Append-Only Audit, and DB Defense-in-Depth Triggers

CREATE TABLE attendance_correction_requests (
    id UUID PRIMARY KEY,
    attendance_record_id UUID NOT NULL REFERENCES attendance_records(id) ON DELETE RESTRICT,
    student_id UUID NOT NULL REFERENCES students(id) ON DELETE RESTRICT,
    original_status VARCHAR(20) NOT NULL,
    requested_status VARCHAR(20) NOT NULL,
    student_explanation VARCHAR(500) NOT NULL,
    request_status VARCHAR(20) NOT NULL,
    reviewed_at TIMESTAMPTZ,
    reviewed_by_teacher_id UUID REFERENCES teachers(id),
    decision_reason VARCHAR(500),
    expired_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_corr_req_orig_status CHECK (original_status = 'ABSENT'),
    CONSTRAINT chk_corr_req_target_status CHECK (requested_status = 'PRESENT'),
    CONSTRAINT chk_corr_req_status CHECK (request_status IN ('PENDING', 'APPROVED', 'REJECTED', 'EXPIRED'))
);

CREATE UNIQUE INDEX uq_att_corr_one_pending_per_record
    ON attendance_correction_requests(attendance_record_id)
    WHERE request_status = 'PENDING';

CREATE INDEX idx_att_corr_req_student ON attendance_correction_requests(student_id, created_at DESC);
CREATE INDEX idx_att_corr_req_status ON attendance_correction_requests(request_status, created_at DESC);
CREATE INDEX idx_att_corr_req_record ON attendance_correction_requests(attendance_record_id);

CREATE TABLE attendance_correction_audit (
    id UUID PRIMARY KEY,
    attendance_record_id UUID NOT NULL UNIQUE REFERENCES attendance_records(id) ON DELETE RESTRICT,
    attendance_session_id UUID NOT NULL REFERENCES attendance_sessions(id) ON DELETE RESTRICT,
    correction_request_id UUID REFERENCES attendance_correction_requests(id) ON DELETE RESTRICT,
    student_id UUID NOT NULL REFERENCES students(id) ON DELETE RESTRICT,
    teacher_id UUID NOT NULL REFERENCES teachers(id) ON DELETE RESTRICT,
    previous_status VARCHAR(20) NOT NULL,
    new_status VARCHAR(20) NOT NULL,
    original_submitted_at TIMESTAMPTZ NOT NULL,
    correction_deadline_at TIMESTAMPTZ NOT NULL,
    corrected_at TIMESTAMPTZ NOT NULL,
    correction_reason VARCHAR(500) NOT NULL,
    correction_origin VARCHAR(30) NOT NULL,
    correlation_id VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_corr_audit_prev CHECK (previous_status = 'ABSENT'),
    CONSTRAINT chk_corr_audit_new CHECK (new_status = 'PRESENT'),
    CONSTRAINT chk_corr_audit_origin CHECK (correction_origin IN ('STUDENT_REQUEST', 'LECTURER_DIRECT'))
);

CREATE INDEX idx_att_corr_audit_session ON attendance_correction_audit(attendance_session_id);
CREATE INDEX idx_att_corr_audit_teacher ON attendance_correction_audit(teacher_id, corrected_at DESC);
CREATE INDEX idx_att_corr_audit_student ON attendance_correction_audit(student_id, corrected_at DESC);

-- Database defense-in-depth: protect submitted attendance sessions & records from deletion or invalid mutation
CREATE OR REPLACE FUNCTION protect_submitted_attendance_session()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.session_status = 'SUBMITTED' THEN
            RAISE EXCEPTION 'Submitted attendance sessions cannot be deleted';
        END IF;
        RETURN OLD;
    END IF;
    IF OLD.session_status = 'SUBMITTED' THEN
        IF NEW.session_status <> 'SUBMITTED'
           OR NEW.original_submitted_at IS DISTINCT FROM OLD.original_submitted_at
           OR NEW.submitted_by IS DISTINCT FROM OLD.submitted_by
           OR NEW.teacher_id IS DISTINCT FROM OLD.teacher_id
           OR NEW.class_date IS DISTINCT FROM OLD.class_date
           OR NEW.timetable_entry_id IS DISTINCT FROM OLD.timetable_entry_id THEN
            RAISE EXCEPTION 'Immutable fields of a submitted attendance session cannot be modified';
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_protect_submitted_attendance_session
    BEFORE UPDATE OR DELETE ON attendance_sessions
    FOR EACH ROW EXECUTE FUNCTION protect_submitted_attendance_session();

CREATE OR REPLACE FUNCTION protect_submitted_attendance_record()
RETURNS TRIGGER AS $$
DECLARE
    v_status VARCHAR(20);
BEGIN
    SELECT session_status INTO v_status
    FROM attendance_sessions
    WHERE id = COALESCE(OLD.attendance_session_id, NEW.attendance_session_id);

    IF TG_OP = 'DELETE' THEN
        IF v_status = 'SUBMITTED' THEN
            RAISE EXCEPTION 'Submitted attendance records cannot be deleted';
        END IF;
        RETURN OLD;
    END IF;

    IF v_status = 'SUBMITTED' THEN
        IF NEW.original_status IS DISTINCT FROM OLD.original_status
           OR NEW.original_marked_at IS DISTINCT FROM OLD.original_marked_at
           OR NEW.student_id IS DISTINCT FROM OLD.student_id
           OR NEW.attendance_session_id IS DISTINCT FROM OLD.attendance_session_id THEN
            RAISE EXCEPTION 'Original status and identity fields of a submitted attendance record are immutable';
        END IF;
        IF NEW.current_status IS DISTINCT FROM OLD.current_status THEN
            IF OLD.current_status <> 'ABSENT' OR NEW.current_status <> 'PRESENT' THEN
                RAISE EXCEPTION 'Only ABSENT to PRESENT transition is permitted on submitted attendance records';
            END IF;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_protect_submitted_attendance_record
    BEFORE UPDATE OR DELETE ON attendance_records
    FOR EACH ROW EXECUTE FUNCTION protect_submitted_attendance_record();
