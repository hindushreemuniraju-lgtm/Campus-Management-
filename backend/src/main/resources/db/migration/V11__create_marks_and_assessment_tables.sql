-- Phase 9: Assessment Policies, Assessments, Marks, Upload Batches, and Immutable Amendment Audit

CREATE TABLE assessment_policies (
    id UUID PRIMARY KEY,
    policy_name VARCHAR(120) NOT NULL,
    scheme_code VARCHAR(40) NOT NULL,
    academic_year_id UUID NOT NULL REFERENCES academic_years(id) ON DELETE RESTRICT,
    department_id UUID REFERENCES departments(id) ON DELETE RESTRICT,
    subject_type VARCHAR(20) NOT NULL,
    version_number INT NOT NULL,
    calculation_strategy VARCHAR(30) NOT NULL,
    best_n_count INT,
    max_internal_marks NUMERIC(6,2) NOT NULL,
    minimum_pass_marks NUMERIC(6,2),
    decimal_scale INT NOT NULL DEFAULT 2,
    absent_handling VARCHAR(30) NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE,
    policy_status VARCHAR(20) NOT NULL,
    created_by VARCHAR(64) NOT NULL,
    activated_by VARCHAR(64),
    activated_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_policy_subject_type CHECK (subject_type IN ('THEORY', 'LABORATORY', 'PROJECT', 'ELECTIVE')),
    CONSTRAINT chk_policy_strategy CHECK (calculation_strategy IN ('SUM_OF_COMPONENTS', 'WEIGHTED_SUM', 'AVERAGE_OF_COMPONENTS', 'BEST_N_AVERAGE', 'SCALED_SUM')),
    CONSTRAINT chk_policy_best_n CHECK (best_n_count IS NULL OR best_n_count > 0),
    CONSTRAINT chk_policy_max_internal CHECK (max_internal_marks > 0),
    CONSTRAINT chk_policy_min_pass CHECK (minimum_pass_marks IS NULL OR (minimum_pass_marks >= 0 AND minimum_pass_marks <= max_internal_marks)),
    CONSTRAINT chk_policy_decimal_scale CHECK (decimal_scale BETWEEN 0 AND 2),
    CONSTRAINT chk_policy_absent_handling CHECK (absent_handling IN ('TREAT_AS_ZERO_IN_AGGREGATE', 'EXCLUDE_FROM_AVERAGE', 'REQUIRE_ALL_COMPONENTS')),
    CONSTRAINT chk_policy_status CHECK (policy_status IN ('DRAFT', 'ACTIVE', 'ARCHIVED')),
    CONSTRAINT chk_policy_dates CHECK (effective_to IS NULL OR effective_to >= effective_from)
);

CREATE UNIQUE INDEX uq_active_assessment_policy_context
    ON assessment_policies (
        academic_year_id,
        COALESCE(department_id, '00000000-0000-0000-0000-000000000000'::uuid),
        subject_type
    )
    WHERE policy_status = 'ACTIVE';

CREATE INDEX idx_policy_year_dept_type ON assessment_policies(academic_year_id, department_id, subject_type, policy_status);

CREATE TABLE assessment_components (
    id UUID PRIMARY KEY,
    policy_id UUID NOT NULL REFERENCES assessment_policies(id) ON DELETE RESTRICT,
    component_code VARCHAR(30) NOT NULL,
    component_name VARCHAR(100) NOT NULL,
    component_type VARCHAR(30) NOT NULL,
    max_raw_marks NUMERIC(6,2) NOT NULL,
    weight_percentage NUMERIC(6,2),
    converted_max_marks NUMERIC(6,2),
    required_component BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_assessment_comp_code UNIQUE (policy_id, component_code),
    CONSTRAINT chk_comp_type CHECK (component_type IN ('INTERNAL_TEST', 'ASSIGNMENT', 'QUIZ', 'LABORATORY', 'SEMINAR', 'OTHER')),
    CONSTRAINT chk_comp_max_raw CHECK (max_raw_marks > 0),
    CONSTRAINT chk_comp_weight CHECK (weight_percentage IS NULL OR (weight_percentage > 0 AND weight_percentage <= 100)),
    CONSTRAINT chk_comp_converted CHECK (converted_max_marks IS NULL OR converted_max_marks > 0)
);

CREATE INDEX idx_comp_policy_order ON assessment_components(policy_id, display_order);

CREATE TABLE assessments (
    id UUID PRIMARY KEY,
    faculty_assignment_id UUID NOT NULL REFERENCES faculty_assignments(id) ON DELETE RESTRICT,
    teacher_id UUID NOT NULL REFERENCES teachers(id) ON DELETE RESTRICT,
    subject_id UUID NOT NULL REFERENCES subjects(id) ON DELETE RESTRICT,
    academic_year_id UUID NOT NULL REFERENCES academic_years(id) ON DELETE RESTRICT,
    department_id UUID NOT NULL REFERENCES departments(id) ON DELETE RESTRICT,
    semester_id UUID NOT NULL REFERENCES semesters(id) ON DELETE RESTRICT,
    section_id UUID NOT NULL REFERENCES sections(id) ON DELETE RESTRICT,
    policy_id UUID REFERENCES assessment_policies(id) ON DELETE RESTRICT,
    component_id UUID REFERENCES assessment_components(id) ON DELETE RESTRICT,
    assessment_title VARCHAR(150) NOT NULL,
    assessment_date DATE NOT NULL,
    max_marks NUMERIC(6,2) NOT NULL,
    description VARCHAR(500),
    assessment_status VARCHAR(20) NOT NULL,
    created_by VARCHAR(64) NOT NULL,
    published_by VARCHAR(64),
    published_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_assessment_max_marks CHECK (max_marks > 0),
    CONSTRAINT chk_assessment_status CHECK (assessment_status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);

CREATE UNIQUE INDEX uq_assessment_component_assignment
    ON assessments (faculty_assignment_id, component_id)
    WHERE component_id IS NOT NULL AND assessment_status <> 'ARCHIVED';

CREATE INDEX idx_assessments_teacher_status ON assessments(teacher_id, assessment_status, assessment_date DESC);
CREATE INDEX idx_assessments_section_subject ON assessments(section_id, subject_id, assessment_status);
CREATE INDEX idx_assessments_dept_sem ON assessments(department_id, semester_id, assessment_status);

CREATE TABLE assessment_marks (
    id UUID PRIMARY KEY,
    assessment_id UUID NOT NULL REFERENCES assessments(id) ON DELETE RESTRICT,
    student_id UUID NOT NULL REFERENCES students(id) ON DELETE RESTRICT,
    enrollment_id UUID REFERENCES student_enrollments(id) ON DELETE RESTRICT,
    result_status VARCHAR(20) NOT NULL,
    raw_marks NUMERIC(6,2),
    original_published_marks NUMERIC(6,2),
    original_published_status VARCHAR(20),
    remarks VARCHAR(300),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_assessment_mark_student UNIQUE (assessment_id, student_id),
    CONSTRAINT chk_mark_status CHECK (result_status IN ('UNMARKED', 'SCORED', 'ABSENT')),
    CONSTRAINT chk_mark_orig_status CHECK (original_published_status IS NULL OR original_published_status IN ('SCORED', 'ABSENT')),
    CONSTRAINT chk_mark_status_consistency CHECK (
        (result_status = 'SCORED' AND raw_marks IS NOT NULL AND raw_marks >= 0)
        OR (result_status IN ('UNMARKED', 'ABSENT') AND raw_marks IS NULL)
    )
);

CREATE INDEX idx_marks_assessment_status ON assessment_marks(assessment_id, result_status);
CREATE INDEX idx_marks_student ON assessment_marks(student_id);

CREATE TABLE marks_amendment_audit (
    id UUID PRIMARY KEY,
    assessment_id UUID NOT NULL REFERENCES assessments(id) ON DELETE RESTRICT,
    assessment_mark_id UUID NOT NULL REFERENCES assessment_marks(id) ON DELETE RESTRICT,
    student_id UUID NOT NULL REFERENCES students(id) ON DELETE RESTRICT,
    teacher_id UUID NOT NULL REFERENCES teachers(id) ON DELETE RESTRICT,
    previous_marks NUMERIC(6,2),
    new_marks NUMERIC(6,2),
    previous_status VARCHAR(20) NOT NULL,
    new_status VARCHAR(20) NOT NULL,
    amendment_reason VARCHAR(500) NOT NULL,
    amended_by VARCHAR(64) NOT NULL,
    amended_at TIMESTAMPTZ NOT NULL,
    correlation_id VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_amend_prev_status CHECK (previous_status IN ('SCORED', 'ABSENT')),
    CONSTRAINT chk_amend_new_status CHECK (new_status IN ('SCORED', 'ABSENT'))
);

CREATE INDEX idx_marks_amend_assessment ON marks_amendment_audit(assessment_id, amended_at DESC);
CREATE INDEX idx_marks_amend_student ON marks_amendment_audit(student_id, amended_at DESC);

CREATE TABLE marks_upload_batches (
    id UUID PRIMARY KEY,
    assessment_id UUID NOT NULL REFERENCES assessments(id) ON DELETE RESTRICT,
    uploaded_by_teacher_id UUID NOT NULL REFERENCES teachers(id) ON DELETE RESTRICT,
    original_filename VARCHAR(255) NOT NULL,
    total_rows INT NOT NULL,
    valid_rows INT NOT NULL,
    invalid_rows INT NOT NULL,
    preview_payload TEXT NOT NULL,
    batch_status VARCHAR(20) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    confirmed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_marks_batch_status CHECK (batch_status IN ('PREVIEWED', 'CONFIRMED', 'EXPIRED'))
);

CREATE INDEX idx_marks_upload_teacher ON marks_upload_batches(uploaded_by_teacher_id, created_at DESC);

-- Defense-in-depth triggers: protect published assessments and original published marks
CREATE OR REPLACE FUNCTION protect_published_assessment()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.assessment_status IN ('PUBLISHED', 'ARCHIVED') THEN
            RAISE EXCEPTION 'Published or archived assessments cannot be deleted';
        END IF;
        RETURN OLD;
    END IF;
    IF OLD.assessment_status = 'PUBLISHED' THEN
        IF NEW.assessment_status = 'DRAFT'
           OR NEW.published_at IS DISTINCT FROM OLD.published_at
           OR NEW.published_by IS DISTINCT FROM OLD.published_by
           OR NEW.teacher_id IS DISTINCT FROM OLD.teacher_id
           OR NEW.subject_id IS DISTINCT FROM OLD.subject_id
           OR NEW.max_marks IS DISTINCT FROM OLD.max_marks THEN
            RAISE EXCEPTION 'Immutable fields of a published assessment cannot be modified';
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_protect_published_assessment
    BEFORE UPDATE OR DELETE ON assessments
    FOR EACH ROW EXECUTE FUNCTION protect_published_assessment();

CREATE OR REPLACE FUNCTION protect_published_marks()
RETURNS TRIGGER AS $$
DECLARE
    v_status VARCHAR(20);
BEGIN
    SELECT assessment_status INTO v_status FROM assessments WHERE id = COALESCE(NEW.assessment_id, OLD.assessment_id);
    IF TG_OP = 'DELETE' THEN
        IF v_status IN ('PUBLISHED', 'ARCHIVED') THEN
            RAISE EXCEPTION 'Marks of a published assessment cannot be deleted';
        END IF;
        RETURN OLD;
    END IF;
    IF v_status = 'PUBLISHED' THEN
        IF NEW.original_published_marks IS DISTINCT FROM OLD.original_published_marks
           OR NEW.original_published_status IS DISTINCT FROM OLD.original_published_status
           OR NEW.student_id IS DISTINCT FROM OLD.student_id
           OR NEW.assessment_id IS DISTINCT FROM OLD.assessment_id THEN
            RAISE EXCEPTION 'Original published marks snapshot cannot be altered';
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_protect_published_marks
    BEFORE UPDATE OR DELETE ON assessment_marks
    FOR EACH ROW EXECUTE FUNCTION protect_published_marks();
