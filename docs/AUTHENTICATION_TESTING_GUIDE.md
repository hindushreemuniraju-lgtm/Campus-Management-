# SmartCampus — Authentication & Import Testing Guide

- **Backend Integration Suite (`AuthAndImportIntegrationTest.java`):**
  - Runs against Testcontainers PostgreSQL 16 + Flyway `V1`–`V7`.
  - Verifies: `401` unauthenticated, `403` missing CSRF, student USN login (normalized), cross-student `403` object-level authorization, teacher/admin isolation, activation token single-use & reuse rejection, password reset, invalid CSV preview, `.xlsx` import + `409` duplicate confirmation block, and a **2,000-row synthetic CSV import**.
- **Frontend Suite (`App.test.tsx`):**
  - Verifies Login, Activate, protected route redirect (`/admin/import` -> `/login`), all 7 palettes (`Deep Teal & Porcelain` default), and Light/Dark/System persistence.
