# SmartCampus — Entity Relationships Guide

- **Owning vs Inverse Side:** In `@ManyToOne` (`StudentEnrollmentEntity.student`), the entity holding `@JoinColumn(name = "student_id")` owns the foreign key.
- **Lazy Loading (`FetchType.LAZY`):** Applied on all `@ManyToOne` associations to prevent N+1 queries and unnecessary joins.
- **Association Entities:** `StudentParentEntity` (`student_parents`) and `StudentEnrollmentEntity` (`student_enrollments`) model M:N and historical relationships with extra attributes (`relationship_type`, `enrolled_on`, `ended_on`, `active`).
- **Deletion Policy:** All foreign keys use `ON DELETE RESTRICT` and JPA avoids `CascadeType.ALL` so deleting a department, teacher, or student never accidentally wipes historical academic records.
