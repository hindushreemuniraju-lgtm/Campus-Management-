# SmartCampus Phase 5 — Dashboard Architecture

## Overview

Phase 5 introduces database-backed, role-scoped dashboards for **Administrator**, **Teacher**, and **Student** users without modifying the existing Flyway `V1`–`V7` schema or weakening Spring Security protections.

```mermaid
flowchart LR
    UI["React + TypeScript SPA\n(AuthenticatedShell + 7 Palettes)"] -->|Session Cookie + X-XSRF-TOKEN| SEC["Spring Security Filter Chain\n(RBAC + CSRF + Session)"]
    SEC -->|/api/v1/admin/**| ADM["Admin Controllers\n(Dashboard, Academics, Students, Teachers, Assignments)"]
    SEC -->|/api/v1/teacher/**| TCH["TeacherDashboardController\n(teacherId-scoped queries)"]
    SEC -->|/api/v1/student/**| STU["StudentDashboardController\n(studentId-scoped queries)"]
    ADM --> REPO["Spring Data JPA Repositories\n(@EntityGraph + Bounded Pageable)"]
    TCH --> REPO
    STU --> REPO
    REPO --> PG[("PostgreSQL 16\n(SmartCampusHikariPool)")]
```

## Key Architectural Decisions

1. **Zero N+1 Directory & Assignment Queries:** `@EntityGraph` and JPQL `JOIN FETCH` / aggregate queries (`GROUP BY` for department/semester counts) keep query counts constant regardless of page size.
2. **Strict Server-Side Scoping:** Teacher and student endpoints extract `teacherId` and `studentId` directly from `SmartCampusUserDetails` (`@AuthenticationPrincipal`), never trusting client-supplied IDs.
3. **Bounded Pagination:** All directory endpoints clamp `page >= 0` and `1 <= size <= 100`.
4. **Deactivation Over Hard Deletion:** Academic structures (`departments`, `academic_years`, `semesters`, `sections`, `subjects`) and `faculty_assignments` preserve historical records via `active = false` and `effective_to` dates.
