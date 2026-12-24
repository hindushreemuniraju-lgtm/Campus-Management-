# SmartCampus — Your Campus. Connected.

A production-oriented, responsive full-stack campus management web application designed for 2,000+ students, lecturers, and administrators.

## Technology Stack
- **Backend:** Java 21 LTS, Spring Boot 3.4.3, Spring Web, Spring Security, Spring Data JPA (Hibernate), Flyway, HikariCP, PostgreSQL 16, OpenAPI/Swagger, Actuator, JUnit 5, Mockito, Testcontainers.
- **Frontend:** React 19, TypeScript, Vite, Tailwind CSS v4, React Router, Motion for React, Lucide Icons, Recharts, Vitest.
- **Infrastructure:** Docker & Docker Compose, Git.

## Project Structure
- `backend/` — Spring Boot modular monolith (`com.smartcampus.*`)
- `frontend/` — React + TypeScript Bento UI (`http://localhost:5173`)
- `docs/` — Architecture, Database ER, API Spec, Security, Attendance Policy, Java Learning Checklist
- `docker-compose.yml` — PostgreSQL 16 service (`localhost:5432`)

## Environment Setup
1. Copy `.env.example` to `.env` and set local placeholder values.
2. Start PostgreSQL:
   ```bash
   docker compose up -d postgres
   ```
3. Start Backend (`http://localhost:8080`):
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```
4. Start Frontend (`http://localhost:5173`):
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

## Testing & Verification
- **Backend:** `cd backend && ./mvnw test`
- **Frontend:** `cd frontend && npm run lint && npm test && npm run build`

## Current Status
- **Phase 1 (Foundation & Animated UI):** Implemented. Includes `GET /api/v1/health`, Flyway baseline migration, responsive Apple-inspired Bento landing page, Light/Dark/System themes, and fictional dashboard previews.
- **Phases 2–12:** Planned (see [DEVELOPMENT_ROADMAP.md](docs/DEVELOPMENT_ROADMAP.md)).
