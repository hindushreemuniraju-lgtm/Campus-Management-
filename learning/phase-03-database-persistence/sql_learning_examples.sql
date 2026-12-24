-- =============================================================================
-- SmartCampus Phase 3 — SQL Learning & Query Plan Examples (PostgreSQL 16)
-- Execute read-only queries against smartcampus-postgres or wrapped in BEGIN/ROLLBACK.
-- =============================================================================

-- 1. Basic filtering & pagination
SELECT usn, first_name, last_name, student_status
FROM students
WHERE student_status = 'ACTIVE'
ORDER BY usn ASC
LIMIT 20 OFFSET 0;

-- 2. Aggregation with GROUP BY & HAVING
SELECT d.department_code, COUNT(e.student_id) AS active_students
FROM departments d
LEFT JOIN student_enrollments e ON e.department_id = d.id AND e.active = TRUE
GROUP BY d.department_code
HAVING COUNT(e.student_id) >= 0
ORDER BY d.department_code;

-- 3. CTE + Window Function (ROW_NUMBER) for latest enrollment per student
WITH ranked_enrollments AS (
    SELECT
        e.student_id,
        d.department_code,
        e.enrolled_on,
        ROW_NUMBER() OVER (PARTITION BY e.student_id ORDER BY e.enrolled_on DESC) AS rn
    FROM student_enrollments e
    JOIN departments d ON d.id = e.department_id
)
SELECT student_id, department_code, enrolled_on
FROM ranked_enrollments
WHERE rn = 1;

-- 4. Index usage verification via EXPLAIN ANALYZE
EXPLAIN ANALYZE
SELECT id, usn, first_name, last_name
FROM students
WHERE usn = '1XX26CS001';
