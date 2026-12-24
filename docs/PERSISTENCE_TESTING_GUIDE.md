# SmartCampus — Persistence Testing Guide

- **Testcontainers PostgreSQL 16 (`AcademicPersistenceIT.java`):**
  - Runs against real `postgres:16-alpine` (not H2) with Flyway `V1`–`V5`.
  - Verifies: clean migrations, entity persistence & mapping, `StudentParentEntity` links, duplicate USN rejection, transaction rollback leaving 0 orphan rows, historical enrollment preservation on promotion, pagination, optimistic locking (`@Version`), and DB unique constraint violations (`DataIntegrityViolationException`).
