# SmartCampus — Phase 3 Practice Exercises

1. **SQL CTEs:** Write a query in `sql_learning_examples.sql` listing teachers with more than 1 active `faculty_assignments` row.
2. **EXPLAIN ANALYZE:** Run `EXPLAIN ANALYZE` on `SELECT * FROM student_enrollments WHERE section_id = ... AND active = TRUE;` and confirm index usage.
3. **JPA Derived Query:** Add `findByActiveTrue(Pageable pageable)` to `DepartmentJpaRepository` and test it in `AcademicPersistenceIT`.
4. **JDBC Batch:** Extend `JdbcPreparedStatementAndTransactionDemo.java` to batch-insert 3 temporary departments with `addBatch()` / `executeBatch()` and roll back.
