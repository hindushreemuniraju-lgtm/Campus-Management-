# Phase 5 Java Learning Guide

## Concepts Covered in Phase 5

1. **Java Records for DTOs:** Every API request and response DTO (`AdminDashboardDto`, `DepartmentDto`, `TeacherProfileView`, `StudentSubjectView`) uses immutable `record` classes for concise, boilerplate-free data transfer.
2. **Java Streams & Collectors:** Grouping, counting, and distinct mapping (`DashboardAggregationAndGroupingLab.java` and `TeacherDashboardController.java`) compute distinct subjects/sections cleanly.
3. **JPQL Aggregations & `@EntityGraph`:** Avoiding N+1 queries by fetching associations declaratively and aggregating counts in PostgreSQL.
4. **Spring Security `@AuthenticationPrincipal`:** Extracting `SmartCampusUserDetails` directly from the authenticated security context to enforce object-level scoping (`teacherId`, `studentId`).
5. **`@Transactional(readOnly = true)` vs `@Transactional`:** Separating read-only dashboard queries from atomic state-changing operations.
