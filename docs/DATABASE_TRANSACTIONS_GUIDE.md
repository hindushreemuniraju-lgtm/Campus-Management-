# SmartCampus — Database Transactions Guide

- **ACID:** Atomicity (all-or-nothing), Consistency (constraints preserved), Isolation (concurrent transaction separation), Durability (WAL persisted).
- **Spring `@Transactional`:**
  - `AcademicPersistenceService.registerStudentWithEnrollment(...)` wraps student insert + enrollment insert in one transaction; any exception rolls back both.
  - `@Transactional(readOnly = true)` optimizes read queries and skips dirty checking.
- **Proxy Caveat:** Spring `@Transactional` uses AOP proxies; self-invocation (`this.otherMethod()`) bypasses the proxy. Never perform external HTTP/WhatsApp calls inside a database transaction.
