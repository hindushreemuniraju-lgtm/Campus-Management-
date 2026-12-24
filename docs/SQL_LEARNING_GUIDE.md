# SmartCampus — SQL Learning Guide

See runnable examples in [`learning/phase-03-database-persistence/sql_learning_examples.sql`](../learning/phase-03-database-persistence/sql_learning_examples.sql).

- **Basics:** `CREATE TABLE`, `ALTER TABLE`, `INSERT`, `SELECT`, `UPDATE`, `DELETE`, `WHERE`, `ORDER BY`, `DISTINCT`, `LIMIT`/`OFFSET`.
- **Conditions:** `AND`, `OR`, `NOT`, `IN`, `BETWEEN`, `LIKE`, `ILIKE` (case-insensitive PostgreSQL match), `IS NULL`, `IS NOT NULL`.
- **Aggregates & Grouping:** `COUNT`, `SUM`, `AVG`, `MIN`, `MAX`, `GROUP BY`, `HAVING`.
- **Joins:** `INNER JOIN` (enrollments + departments), `LEFT JOIN` (all departments even with 0 students), `RIGHT JOIN`, `FULL OUTER JOIN`, `CROSS JOIN`.
- **Advanced SQL:** Subqueries, CTEs (`WITH ranked_enrollments AS (...)`), Window Functions (`ROW_NUMBER() OVER (PARTITION BY ...)`), `EXISTS`, `UNION`, `CASE`, `EXPLAIN ANALYZE`.
