# SmartCampus — Query Optimization Guide

To support 2,000+ students, lecturers, and administrators without N+1 queries or unbounded memory loads:

1. **Database-Side Aggregations:** `StudentJpaRepository.countActiveStudentsByDepartment()` and `countActiveStudentsBySemester()` use `GROUP BY` JPQL queries returning `List<Object[]>` instead of loading all student entities into Java memory.
2. **Batch Lookup Maps (`findByStudentIdInAndActiveTrue`, `findByStudentIdIn`, `findByTeacherIdIn`):** Directory pages fetch only the current page's 15–20 IDs, then resolve enrollments and user statuses in 2 batched `IN (...)` queries.
3. **`@EntityGraph`:** `TeacherJpaRepository.searchDirectory` and `FacultyAssignmentJpaRepository.searchAssignments` eagerly fetch required associations in a single `JOIN` query.
4. **Bounded `PageRequest`:** Every paginated endpoint enforces `page >= 0` and `size <= 100`.
5. **Read-Only Transactions:** All dashboard and directory `GET` handlers use `@Transactional(readOnly = true)` to avoid unnecessary Hibernate dirty-checking overhead.
