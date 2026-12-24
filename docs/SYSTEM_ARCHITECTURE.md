# SmartCampus — System Architecture

## 1. Architectural Style: Modular Monolith
SmartCampus uses a **modular monolith** architecture in Java 21 + Spring Boot. Features are isolated into domain packages (`auth`, `student`, `teacher`, `admin`, `department`, `subject`, `timetable`, `attendance`, `examination`, `notification`, `audit`) while sharing a single deployable unit and ACID PostgreSQL transactions. This avoids premature microservice complexity while preserving clean module boundaries for future extraction if required.

## 2. Backend Layers
1. **Controller Layer (`*Controller`):** Exposes `/api/v1/**` REST endpoints, binds & validates DTOs (`@Valid`), and delegates to services.
2. **Service Layer (`*Service`):** Enforces business rules (e.g., 24-hour attendance lock using injected `Clock`), coordinates `@Transactional` boundaries.
3. **Repository Layer (`*Repository`):** Spring Data JPA / JDBC interfaces for PostgreSQL persistence.
4. **Entity & Domain Model Layer:** JPA entities mapped to PostgreSQL tables with UTC `Instant` timestamps.
5. **DTO Layer:** Immutable Java `record` types for request/response payloads (`ApiResponse<T>`, `ApiError`).
6. **Security Layer:** Spring Security filter chain, BCrypt (`12` rounds), RBAC, object-level authorization, restricted CORS.
7. **Configuration Layer:** `ClockConfig`, `OpenApiConfig`, HikariCP, Flyway, profile-specific YAML.
8. **Exception Handling Layer:** `GlobalExceptionHandler` (`@RestControllerAdvice`) producing standardized `ApiError` responses without stack-trace leaks.
9. **Validation & Utility Layer:** Jakarta Bean Validation annotations and custom domain validators.
10. **Background Notification Layer:** Transactional outbox poller + async Meta WhatsApp Cloud API worker (Phase 10).

## 3. System Architecture Diagram

```mermaid
flowchart LR
    Client["React + TypeScript + Vite<br/>(Browser / Mobile / Desktop)"] -->|HTTPS + JSON /api/v1| Security["Spring Security Filter Chain<br/>(CORS, Auth, RBAC, Rate Limit)"]
    Security --> Controllers["Controller Layer<br/>(Validation & DTOs)"]
    Controllers --> Services["Service Layer<br/>(Business Rules, @Transactional, UTC Clock)"]
    Services --> Repos["Repository Layer<br/>(Spring Data JPA / JDBC)"]
    Repos --> Pool["HikariCP Connection Pool"]
    Pool --> DB[("PostgreSQL 16<br/>Flyway Migrations & Triggers")]
    Services -->|Same TX| Outbox[("notification_outbox")]
    Worker["Async Notification Worker<br/>(Phase 10)"] -->|Poll & Retry| Outbox
    Worker -->|HTTPS| WhatsApp["Meta WhatsApp Cloud API<br/>(Mock in Dev)"]
```

## 4. Key Flows
- **Frontend to Backend:** React calls `/api/v1/**` via `fetch` with strict CORS in dev (`http://localhost:5173`) and same-origin/HTTPS in production.
- **Database & Transactions:** Services wrap multi-table writes (e.g., attendance submission + outbox insert) in `@Transactional` so partial writes never occur.
- **Future Scaling:** Stateless API instances behind a load balancer, HikariCP pooling, indexed queries, read replicas for reporting, and dedicated notification worker scaling.
