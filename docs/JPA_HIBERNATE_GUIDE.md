# SmartCampus — JPA & Hibernate Guide

- **Entity Lifecycle:** `Transient` (new object) -> `Managed` (inside `EntityManager` persistence context; dirty-checked on flush/commit) -> `Detached` (after transaction closes) -> `Removed`.
- **Annotations Used:** `@Entity`, `@Table`, `@Id`, `@Column`, `@MappedSuperclass` (`BaseAuditableEntity`), `@Version` (optimistic locking), `@Enumerated(EnumType.STRING)`, `@Convert` (`StudentUsnConverter`, `FacultyIdConverter`, `DepartmentCodeConverter`, `SubjectCodeConverter`, `EmailAddressConverter`), `@Embedded`/`@Embeddable` (`AcademicPeriodEmbeddable`).
- **Best Practices:** `spring.jpa.open-in-view=false`, `ddl-auto: validate`, no global second-level cache, explicit `@Transactional` boundaries.
