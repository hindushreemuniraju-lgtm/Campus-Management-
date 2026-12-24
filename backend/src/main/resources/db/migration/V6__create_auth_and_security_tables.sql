-- =============================================================================
-- SmartCampus Phase 4 — V6: Authentication, Roles, Tokens, Preferences & Audit
-- =============================================================================

CREATE TABLE roles (
    id   UUID        PRIMARY KEY,
    name VARCHAR(30) NOT NULL,
    CONSTRAINT uq_roles_name UNIQUE (name),
    CONSTRAINT chk_roles_name CHECK (name IN ('STUDENT', 'TEACHER', 'ADMIN'))
);

INSERT INTO roles (id, name) VALUES
    ('00000000-0000-0000-0000-000000000001', 'STUDENT'),
    ('00000000-0000-0000-0000-000000000002', 'TEACHER'),
    ('00000000-0000-0000-0000-000000000003', 'ADMIN');

CREATE TABLE users (
    id                   UUID         PRIMARY KEY,
    login_identifier     VARCHAR(60)  NOT NULL,
    password_hash        VARCHAR(120) NOT NULL,
    account_status       VARCHAR(30)  NOT NULL,
    must_change_password BOOLEAN      NOT NULL DEFAULT TRUE,
    student_id           UUID,
    teacher_id           UUID,
    last_login_at        TIMESTAMPTZ,
    password_changed_at  TIMESTAMPTZ,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    version              BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_users_login_identifier UNIQUE (login_identifier),
    CONSTRAINT uq_users_student_id UNIQUE (student_id),
    CONSTRAINT uq_users_teacher_id UNIQUE (teacher_id),
    CONSTRAINT fk_users_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE RESTRICT,
    CONSTRAINT fk_users_teacher FOREIGN KEY (teacher_id) REFERENCES teachers (id) ON DELETE RESTRICT,
    CONSTRAINT chk_users_status CHECK (account_status IN ('PENDING_ACTIVATION', 'ACTIVE', 'TEMPORARILY_LOCKED', 'DISABLED')),
    CONSTRAINT chk_users_profile_link CHECK (NOT (student_id IS NOT NULL AND teacher_id IS NOT NULL))
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL,
    role_id UUID NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
);

CREATE TABLE account_activation_tokens (
    id          UUID        PRIMARY KEY,
    user_id     UUID        NOT NULL,
    token_hash  VARCHAR(64) NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_activation_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_activation_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_activation_user_expires ON account_activation_tokens (user_id, expires_at);

CREATE TABLE password_reset_tokens (
    id          UUID        PRIMARY KEY,
    user_id     UUID        NOT NULL,
    token_hash  VARCHAR(64) NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_reset_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_reset_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_reset_user_expires ON password_reset_tokens (user_id, expires_at);

CREATE TABLE user_preferences (
    user_id    UUID        PRIMARY KEY,
    palette    VARCHAR(40) NOT NULL DEFAULT 'deep-teal',
    theme_mode VARCHAR(20) NOT NULL DEFAULT 'light',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_preferences_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_preferences_theme CHECK (theme_mode IN ('light', 'dark', 'system'))
);

CREATE TABLE authentication_audit_logs (
    id               UUID         PRIMARY KEY,
    actor_identifier VARCHAR(60),
    target_user_id   UUID,
    event_type       VARCHAR(50)  NOT NULL,
    outcome          VARCHAR(20)  NOT NULL,
    details          VARCHAR(255),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_auth_audit_created ON authentication_audit_logs (created_at DESC);
CREATE INDEX idx_auth_audit_actor ON authentication_audit_logs (actor_identifier, created_at DESC);
