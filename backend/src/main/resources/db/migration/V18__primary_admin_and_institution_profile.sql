-- =============================================================================
-- SmartCampus Production Readiness — V18: Primary Admin Governance,
-- One-Time Bootstrap Lock, and Institution Profile Setup
-- =============================================================================
-- Safe on both:
--   1. Existing development databases (promotes earliest existing ADMIN to
--      PRIMARY_ADMIN while preserving all existing accounts and records).
--   2. Empty clean production databases (inserts role schema only; ZERO
--      demo users, students, teachers, subjects, or timetables are created).
-- =============================================================================

ALTER TABLE roles DROP CONSTRAINT IF EXISTS chk_roles_name;
ALTER TABLE roles ADD CONSTRAINT chk_roles_name
    CHECK (name IN ('STUDENT', 'TEACHER', 'ADMIN', 'PRIMARY_ADMIN'));

INSERT INTO roles (id, name) VALUES
    ('00000000-0000-0000-0000-000000000004', 'PRIMARY_ADMIN')
ON CONFLICT (id) DO NOTHING;

-- Optional contact email for administrator accounts without student/teacher records
ALTER TABLE users ADD COLUMN IF NOT EXISTS email VARCHAR(160);

-- One-time bootstrap completion lock so bootstrap credentials can never be reused
CREATE TABLE IF NOT EXISTS system_bootstrap_state (
    bootstrap_key  VARCHAR(64) PRIMARY KEY,
    initialized_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    initialized_by VARCHAR(64) NOT NULL
);

-- Safely promote the earliest existing ADMIN account (if any) to also hold PRIMARY_ADMIN.
-- Keeping ADMIN guarantees backward compatibility with existing hasRole('ADMIN') guards.
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, '00000000-0000-0000-0000-000000000004'
FROM users u
JOIN user_roles ur ON ur.user_id = u.id
JOIN roles r ON r.id = ur.role_id
WHERE r.name = 'ADMIN'
  AND NOT EXISTS (
      SELECT 1
      FROM user_roles ur2
      JOIN roles r2 ON r2.id = ur2.role_id
      WHERE r2.name = 'PRIMARY_ADMIN'
  )
ORDER BY u.created_at ASC, u.login_identifier ASC
LIMIT 1
ON CONFLICT DO NOTHING;

-- If an existing database already had an ADMIN promoted above, record bootstrap lock
-- so bootstrap env vars cannot silently inject a second/replacement primary admin.
INSERT INTO system_bootstrap_state (bootstrap_key, initialized_at, initialized_by)
SELECT 'PRIMARY_ADMIN_INITIALIZED', NOW(), 'FLYWAY_V18_EXISTING_ADMIN'
WHERE EXISTS (
    SELECT 1
    FROM user_roles ur
    JOIN roles r ON r.id = ur.role_id
    WHERE r.name = 'PRIMARY_ADMIN'
)
ON CONFLICT (bootstrap_key) DO NOTHING;

-- First-time college setup metadata (empty on clean production init; zero demo data)
CREATE TABLE IF NOT EXISTS institution_profile (
    id               UUID         PRIMARY KEY,
    institution_name VARCHAR(200) NOT NULL,
    institution_code VARCHAR(40),
    address          VARCHAR(400),
    contact_email    VARCHAR(160),
    contact_phone    VARCHAR(40),
    campus_timezone  VARCHAR(64)  NOT NULL DEFAULT 'Asia/Kolkata',
    updated_by       VARCHAR(64),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
