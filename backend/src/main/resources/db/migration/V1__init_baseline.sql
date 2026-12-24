-- =============================================================================
-- SmartCampus Phase 1: Minimal Baseline Migration
-- Verifies Flyway execution and PostgreSQL connectivity.
-- Full 30-table domain schema will be introduced progressively in Phase 3+.
-- =============================================================================

CREATE TABLE IF NOT EXISTS system_metadata (
    meta_key        VARCHAR(100) PRIMARY KEY,
    meta_value      VARCHAR(255) NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

INSERT INTO system_metadata (meta_key, meta_value)
VALUES ('schema.phase', 'phase-1-foundation')
ON CONFLICT (meta_key) DO NOTHING;
