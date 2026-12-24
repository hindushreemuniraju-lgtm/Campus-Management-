# SmartCampus — Database Security Guide

- **No Auth Credentials in Academic Tables:** `students` and `teachers` contain no passwords.
- **Parameterized SQL:** All JPA queries, JPQL `@Query`, and JDBC `PreparedStatement`s bind parameters safely.
- **Localhost Binding & Secrets:** PostgreSQL binds to `localhost:5432` in development; credentials come from `.env` (gitignored).
- **Least Privilege & Future Roles:** Production deployments should separate Flyway migration credentials from the runtime application role.
