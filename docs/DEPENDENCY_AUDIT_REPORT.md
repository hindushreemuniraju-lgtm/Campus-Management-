# SmartCampus — Dependency & Secret Audit Report (Phase 11)

## 1. Production Dependencies
- **Backend (`pom.xml`):** Java `21`, Spring Boot `3.4.3`, Flyway, PostgreSQL JDBC `42.7.5`, HikariCP, Apache PDFBox `3.0.4`, TwelveMonkeys `imageio-webp:3.12.0`, Tess4J `5.14.0`, Apache POI `5.4.0`, Commons CSV `1.13.0`, Springdoc `2.8.5`, Testcontainers `1.21.0`.
- **Frontend (`npm audit --omit=dev`):** **`found 0 vulnerabilities`** in production runtime dependencies.
- **Frontend Dev Dependencies (`npm audit`):** 5 findings (`1 moderate`, `2 high`, `2 critical`, e.g., `parse5` in build/test tooling only); avoided blind `npm audit fix --force`.

## 2. Secret & Storage Hygiene
- Backend source scan found `0` log statements exposing `password`, `token`, `secret`, or `csrf`.
- Frontend `localStorage` stores only `smartcampus-theme` and `smartcampus-palette`; zero `sessionStorage` or `dangerouslySetInnerHTML` usage.
- `.gitignore` excludes `backups/`, `.env`, `target/`, `node_modules/`, and `dist/`.
