# =============================================================================
# SmartCampus — Idempotent Development-Only Academic Structure Seed Script
# Safely inserts fictional departments, academic year, semesters, sections,
# and subjects into smartcampus-postgres using ON CONFLICT DO NOTHING.
# =============================================================================

$ErrorActionPreference = "Stop"

$dockerBin = "C:\Program Files\Docker\Docker\resources\bin"
if (Test-Path $dockerBin) {
    $env:Path = "$dockerBin;$env:Path"
}

$sql = @"
INSERT INTO departments (id, department_code, department_name, active) VALUES
    ('11111111-1111-1111-1111-111111111111', 'CSE', 'Computer Science & Engineering', TRUE),
    ('11111111-1111-1111-1111-111111111112', 'ECE', 'Electronics & Communication Engineering', TRUE)
ON CONFLICT (department_code) DO NOTHING;

INSERT INTO academic_years (id, year_label, start_date, end_date, active) VALUES
    ('22222222-2222-2222-2222-222222222222', '2026-27', '2026-08-01', '2027-05-31', TRUE)
ON CONFLICT (year_label) DO NOTHING;

INSERT INTO semesters (id, academic_year_id, semester_number, start_date, end_date, active) VALUES
    ('33333333-3333-3333-3333-333333333333', '22222222-2222-2222-2222-222222222222', 3, '2026-08-01', '2026-12-31', TRUE),
    ('33333333-3333-3333-3333-333333333334', '22222222-2222-2222-2222-222222222222', 4, '2027-01-01', '2027-05-31', TRUE)
ON CONFLICT (academic_year_id, semester_number) DO NOTHING;

INSERT INTO sections (id, department_id, semester_id, section_name, active) VALUES
    ('44444444-4444-4444-4444-444444444441', '11111111-1111-1111-1111-111111111111', '33333333-3333-3333-3333-333333333333', 'A', TRUE),
    ('44444444-4444-4444-4444-444444444442', '11111111-1111-1111-1111-111111111111', '33333333-3333-3333-3333-333333333333', 'B', TRUE),
    ('44444444-4444-4444-4444-444444444443', '11111111-1111-1111-1111-111111111112', '33333333-3333-3333-3333-333333333333', 'A', TRUE)
ON CONFLICT (department_id, semester_id, section_name) DO NOTHING;

INSERT INTO subjects (id, subject_code, subject_name, credits, subject_type, active) VALUES
    ('55555555-5555-5555-5555-555555555551', 'CS301', 'Java Programming', 4, 'THEORY', TRUE),
    ('55555555-5555-5555-5555-555555555552', 'CS302', 'Database Management Systems', 4, 'THEORY', TRUE)
ON CONFLICT (subject_code) DO NOTHING;
"@

$sql | docker exec -i smartcampus-postgres psql -U smartcampus_app -d smartcampus
if ($LASTEXITCODE -ne 0) {
    throw "Failed to seed development academic data."
}

Write-Host "Development academic structure seeded idempotently." -ForegroundColor Green
