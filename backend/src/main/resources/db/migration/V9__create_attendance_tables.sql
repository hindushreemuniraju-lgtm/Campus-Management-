-- Phase 7: Digital Attendance Sessions and Records (immutable original submission timestamps)

CREATE TABLE attendance_sessions (
    id UUID PRIMARY KEY,
    timetable_entry_id UUID NOT NULL REFERENCES timetable_entries(id) ON DELETE RESTRICT,
    class_date DATE NOT NULL,
    academic_year_id UUID NOT NULL REFERENCES academic_years(id),
    department_id UUID NOT NULL REFERENCES departments(id),
    semester_id UUID NOT NULL REFERENCES semesters(id),
    section_id UUID NOT NULL REFERENCES sections(id),
    subject_id UUID NOT NULL REFERENCES subjects(id),
    faculty_assignment_id UUID NOT NULL REFERENCES faculty_assignments(id),
    teacher_id UUID NOT NULL REFERENCES teachers(id),
    scheduled_start_time TIME NOT NULL,
    scheduled_end_time TIME NOT NULL,
    session_status VARCHAR(20) NOT NULL,
    original_submitted_at TIMESTAMPTZ,
    submitted_by VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_attendance_entry_date UNIQUE (timetable_entry_id, class_date),
    CONSTRAINT chk_attendance_session_status CHECK (session_status IN ('DRAFT', 'SUBMITTED')),
    CONSTRAINT chk_attendance_session_time CHECK (scheduled_end_time > scheduled_start_time)
);

CREATE TABLE attendance_records (
    id UUID PRIMARY KEY,
    attendance_session_id UUID NOT NULL REFERENCES attendance_sessions(id) ON DELETE RESTRICT,
    student_id UUID NOT NULL REFERENCES students(id) ON DELETE RESTRICT,
    enrollment_id UUID REFERENCES student_enrollments(id) ON DELETE RESTRICT,
    original_status VARCHAR(20),
    current_status VARCHAR(20),
    original_marked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_attendance_record_session_student UNIQUE (attendance_session_id, student_id),
    CONSTRAINT chk_attendance_original_status CHECK (original_status IS NULL OR original_status IN ('PRESENT', 'ABSENT')),
    CONSTRAINT chk_attendance_current_status CHECK (current_status IS NULL OR current_status IN ('PRESENT', 'ABSENT'))
);

CREATE INDEX idx_att_sessions_teacher_date ON attendance_sessions(teacher_id, class_date DESC);
CREATE INDEX idx_att_sessions_section_date ON attendance_sessions(section_id, class_date DESC);
CREATE INDEX idx_att_sessions_status_date ON attendance_sessions(session_status, class_date DESC);
CREATE INDEX idx_att_records_student ON attendance_records(student_id);
CREATE INDEX idx_att_records_session_status ON attendance_records(attendance_session_id, current_status);
