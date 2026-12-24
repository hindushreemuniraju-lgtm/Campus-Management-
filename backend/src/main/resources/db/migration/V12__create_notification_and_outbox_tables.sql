-- Phase 10: Notification Centre, Transactional Outbox, Preferences, Delivery Attempts, Announcements & Push Readiness

CREATE TABLE notification_templates (
    id UUID PRIMARY KEY,
    event_type VARCHAR(50) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    template_key VARCHAR(80) NOT NULL UNIQUE,
    subject_template VARCHAR(200),
    body_template TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_notif_tpl_channel CHECK (channel IN ('IN_APP', 'EMAIL', 'WHATSAPP', 'PUSH'))
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    event_type VARCHAR(50) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    action_url VARCHAR(255),
    reference_type VARCHAR(50),
    reference_id UUID,
    deduplication_key VARCHAR(160),
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_notif_priority CHECK (priority IN ('LOW', 'NORMAL', 'HIGH', 'URGENT'))
);

CREATE INDEX idx_notif_created ON notifications(created_at DESC);
CREATE INDEX idx_notif_dedup ON notifications(deduplication_key);

CREATE TABLE notification_recipients (
    id UUID PRIMARY KEY,
    notification_id UUID NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
    recipient_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_notification_recipient UNIQUE (notification_id, recipient_user_id)
);

CREATE INDEX idx_notif_recip_user_unread ON notification_recipients(recipient_user_id, read_at, created_at DESC);

CREATE TABLE notification_preferences (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    channel VARCHAR(20) NOT NULL,
    event_category VARCHAR(40) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_notif_pref_user_chan_cat UNIQUE (user_id, channel, event_category),
    CONSTRAINT chk_notif_pref_channel CHECK (channel IN ('IN_APP', 'EMAIL', 'WHATSAPP', 'PUSH')),
    CONSTRAINT chk_notif_pref_category CHECK (event_category IN ('ATTENDANCE', 'TIMETABLE', 'MARKS', 'ANNOUNCEMENTS', 'SECURITY'))
);

CREATE TABLE notification_outbox (
    id UUID PRIMARY KEY,
    event_type VARCHAR(50) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    deduplication_key VARCHAR(180) NOT NULL UNIQUE,
    recipient_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    recipient_contact VARCHAR(160),
    recipient_type VARCHAR(30) NOT NULL,
    subject VARCHAR(200),
    payload_json TEXT NOT NULL,
    reference_type VARCHAR(50),
    reference_id UUID,
    mandatory_security BOOLEAN NOT NULL DEFAULT FALSE,
    delivery_status VARCHAR(25) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    next_attempt_at TIMESTAMPTZ NOT NULL,
    claimed_by VARCHAR(80),
    claimed_at TIMESTAMPTZ,
    claim_expires_at TIMESTAMPTZ,
    last_error VARCHAR(500),
    provider_message_id VARCHAR(120),
    expires_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_outbox_channel CHECK (channel IN ('IN_APP', 'EMAIL', 'WHATSAPP', 'PUSH')),
    CONSTRAINT chk_outbox_recipient_type CHECK (recipient_type IN ('USER', 'PARENT_GUARDIAN', 'DEVICE')),
    CONSTRAINT chk_outbox_status CHECK (delivery_status IN ('PENDING', 'PROCESSING', 'RETRY_SCHEDULED', 'ACCEPTED', 'DELIVERED', 'FAILED', 'SKIPPED', 'CANCELLED', 'UNKNOWN'))
);

CREATE INDEX idx_outbox_poll ON notification_outbox(delivery_status, next_attempt_at);
CREATE INDEX idx_outbox_stale_claim ON notification_outbox(delivery_status, claim_expires_at);
CREATE INDEX idx_outbox_created ON notification_outbox(created_at DESC);

CREATE TABLE notification_delivery_attempts (
    id UUID PRIMARY KEY,
    outbox_id UUID NOT NULL REFERENCES notification_outbox(id) ON DELETE CASCADE,
    attempt_number INT NOT NULL,
    provider_name VARCHAR(60) NOT NULL,
    outcome_status VARCHAR(25) NOT NULL,
    provider_message_id VARCHAR(120),
    error_summary VARCHAR(500),
    attempted_at TIMESTAMPTZ NOT NULL,
    duration_ms BIGINT NOT NULL
);

CREATE INDEX idx_delivery_attempts_outbox ON notification_delivery_attempts(outbox_id, attempt_number DESC);

CREATE TABLE notification_audit_logs (
    id UUID PRIMARY KEY,
    actor_identifier VARCHAR(64) NOT NULL,
    action_type VARCHAR(50) NOT NULL,
    target_id UUID,
    details VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_notif_audit_created ON notification_audit_logs(created_at DESC);

CREATE TABLE campus_announcements (
    id UUID PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    target_scope VARCHAR(30) NOT NULL,
    department_id UUID REFERENCES departments(id) ON DELETE RESTRICT,
    semester_id UUID REFERENCES semesters(id) ON DELETE RESTRICT,
    section_id UUID REFERENCES sections(id) ON DELETE RESTRICT,
    announcement_status VARCHAR(20) NOT NULL,
    scheduled_publish_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    recipient_count INT NOT NULL DEFAULT 0,
    created_by VARCHAR(64) NOT NULL,
    published_by VARCHAR(64),
    published_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_ann_priority CHECK (priority IN ('LOW', 'NORMAL', 'HIGH', 'URGENT')),
    CONSTRAINT chk_ann_scope CHECK (target_scope IN ('ALL_USERS', 'ALL_STUDENTS', 'ALL_TEACHERS', 'DEPARTMENT', 'SEMESTER', 'SECTION')),
    CONSTRAINT chk_ann_status CHECK (announcement_status IN ('DRAFT', 'SCHEDULED', 'PUBLISHED', 'ARCHIVED'))
);

CREATE INDEX idx_ann_status_created ON campus_announcements(announcement_status, created_at DESC);

CREATE TABLE push_device_registrations (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    platform VARCHAR(20) NOT NULL,
    device_token_hash VARCHAR(64) NOT NULL UNIQUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    registered_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT chk_push_platform CHECK (platform IN ('WEB', 'ANDROID', 'IOS'))
);

CREATE INDEX idx_push_user_active ON push_device_registrations(user_id, active);

-- Seed baseline notification templates
INSERT INTO notification_templates (id, event_type, channel, template_key, subject_template, body_template, active, created_at, updated_at)
VALUES
    ('10000000-0000-0000-0000-000000000001', 'ACCOUNT_INVITATION', 'EMAIL', 'ACCOUNT_INVITATION_EMAIL', 'Activate your SmartCampus account', 'Hello {{name}}, please activate your SmartCampus account ({{identifier}}) before {{expiresAtIst}}.', TRUE, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000002', 'PASSWORD_RESET', 'EMAIL', 'PASSWORD_RESET_EMAIL', 'SmartCampus Password Reset Request', 'A password reset was requested for {{identifier}}. Valid until {{expiresAtIst}}.', TRUE, NOW(), NOW()),
    ('10000000-0000-0000-0000-000000000003', 'ATTENDANCE_ABSENT', 'WHATSAPP', 'ATTENDANCE_ABSENT_WHATSAPP', NULL, 'SmartCampus Attendance Alert\nStudent: {{studentName}} ({{usn}})\nSubject: {{subjectName}}\nClass: {{classTime}}\nDate: {{classDate}}\nAttendance: ABSENT\nResponsible Lecturer: {{lecturerName}}\nInstitution-approved contact: {{approvedContact}}\nCorrection Deadline: {{deadlineIst}}', TRUE, NOW(), NOW());
