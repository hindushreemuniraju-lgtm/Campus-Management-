# SmartCampus — Pagination, Querying & N+1 Prevention Guide

- **Bounded Pagination:** `AcademicPersistenceService` clamps page size to `MAX_PAGE_SIZE = 100` using `PageRequest.of(page, size, Sort.by("usn").ascending())` for stable ordering.
- **N+1 Prevention:**
  - `TeacherJpaRepository`, `StudentParentJpaRepository`, `StudentEnrollmentJpaRepository`, and `FacultyAssignmentJpaRepository` use `@EntityGraph(attributePaths = ...)` to fetch required `@ManyToOne` associations in a single SQL `JOIN`.
  - `spring.jpa.open-in-view=false` prevents accidental lazy queries during HTTP serialization.
