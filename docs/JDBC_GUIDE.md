# SmartCampus — JDBC Guide

- **Architecture:** `DataSource` (HikariCP) -> `Connection` -> `PreparedStatement` -> `ResultSet`.
- **SQL Injection Prevention:** Always use `?` parameter placeholders in `PreparedStatement` (`ps.setString(1, usn)`), never string concatenation.
- **Transactions:** `conn.setAutoCommit(false)`, `conn.commit()`, `conn.rollback()`, and `try-with-resources` to guarantee connections/statements/result sets close automatically.
- **Runnable Example:** [`learning/phase-03-database-persistence/JdbcPreparedStatementAndTransactionDemo.java`](../learning/phase-03-database-persistence/JdbcPreparedStatementAndTransactionDemo.java).
- **JdbcTemplate:** Eliminates boilerplate `Connection`/`ResultSet` closing while still using `PreparedStatement` under the hood (used in `HealthController`).
