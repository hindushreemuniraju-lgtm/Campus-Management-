# SmartCampus — Production Deployment, Main Admin Setup & Rollback Guide

> **Important:** Do **not** deploy publicly until TLS certificates, strong random secrets, institutional SMTP wiring (if automated emails are desired), and live browser acceptance testing are completed and approved by the institution.

## 1. Architecture Summary
- **Frontend + Reverse Proxy:** `frontend/Dockerfile` (Node 22 build → `nginx:1.27-alpine`) with `nginx/nginx.prod.conf` serving the React production build and proxying `/api/` to `backend:8080` over the private Docker network (`same-origin`).
- **Backend:** `backend/Dockerfile` (`eclipse-temurin:21-jre-alpine` + `tesseract-ocr` + `tesseract-ocr-data-eng`), running as non-root `smartcampus` with `SPRING_PROFILES_ACTIVE=prod`.
- **Database:** `postgres:16-alpine` with persistent volume `smartcampus_prod_pgdata` and **zero public host ports exposed**.
- **Secrets & Environment:** All credentials are supplied through `.env.prod` (copied from `.env.prod.example`, gitignored). No hardcoded production passwords exist in source control.
- **Dev-Only Features Disabled in `prod`:**
  - `smartcampus.security.expose-dev-tokens: false` (raw activation/recovery tokens are omitted from API responses).
  - `/api/v1/admin/accounts/activations/email-preview` returns `403 FEATURE_DISABLED`.
  - Swagger UI & `/v3/api-docs` are disabled.
  - `SESSION_COOKIE_SECURE=true`, `SESSION_COOKIE_SAME_SITE=lax`, `server.error.include-stacktrace=never`.
  - `CSP frame-ancestors 'self'`.
  - External SMTP, WhatsApp, and Push default to `false` (note: live SMTP transport requires wiring a mail client such as `spring-boot-starter-mail` before enabling `SMTP_EMAIL_ENABLED=true`).

## 2. Clean Production Database Initialization
SmartCampus **never** copies development/demonstration records into production and **never** deletes an existing development database automatically.

- **Option A — Fresh Docker Production Stack (`docker-compose.prod.yml`):**
  Creates a brand-new `smartcampus_prod_pgdata` volume with an empty `smartcampus_prod` database. On first startup, Flyway automatically executes `V1`–`V18`, creating:
  - Schema tables, constraints, and indexes.
  - The 4 required system roles (`STUDENT`, `TEACHER`, `ADMIN`, `PRIMARY_ADMIN`).
  - **Zero** demo students, faculty, subjects, timetables, attendance, marks, aliases, OCR jobs, activation tokens, notifications, or institution profile rows.
- **Option B — Separate Clean Database Inside an Existing PostgreSQL Container:**
  ```powershell
  powershell -ExecutionPolicy Bypass -File scripts\init-prod-db.ps1 -TargetDatabase smartcampus_prod
  ```
  This script refuses to touch `smartcampus` or overwrite any existing database.

## 3. One-Time Main Administrator (`PRIMARY_ADMIN`) Setup
1. Copy `.env.prod.example` to `.env.prod` and fill in strong random values for:
   - `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`
   - `APP_FRONTEND_BASE_URL` and `CORS_ALLOWED_ORIGINS` (exact HTTPS origin)
2. Temporarily configure the one-time bootstrap variables in `.env.prod`:
   ```env
   SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED=true
   BOOTSTRAP_ADMIN_ID=MAINADMIN
   BOOTSTRAP_ADMIN_EMAIL=principal@your-institution.edu
   BOOTSTRAP_ADMIN_PASSWORD=<strong-unique-temporary-secret>
   ```
3. Place valid TLS certificates at `./certs/fullchain.pem` and `./certs/privkey.pem`.
4. Start the production stack:
   ```powershell
   docker compose --env-file .env.prod -f docker-compose.prod.yml up -d --build
   ```
5. On startup, `AdminBootstrapRunner`:
   - Verifies neither `system_bootstrap_state` (`PRIMARY_ADMIN_INITIALIZED`) nor any existing admin account exists.
   - Provisions the initial user with both `PRIMARY_ADMIN` and `ADMIN` roles and `mustChangePassword = true`.
   - Writes the permanent lock row `PRIMARY_ADMIN_INITIALIZED` into `system_bootstrap_state`.
   - Records `PRIMARY_ADMIN_BOOTSTRAP` in `authentication_audit_logs` without logging passwords or tokens.
6. **Immediately** sign in over HTTPS as the Primary Administrator and set a permanent password (enforced on first login).
7. Edit `.env.prod`:
   ```env
   SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED=false
   BOOTSTRAP_ADMIN_PASSWORD=
   ```
   Restart only the backend container:
   ```powershell
   docker compose --env-file .env.prod -f docker-compose.prod.yml up -d backend
   ```
   Even if bootstrap variables are accidentally left enabled later, `AdminBootstrapRunner` permanently refuses to run again.

## 4. Administrator Governance Policy (Max 2 Admins)
- SmartCampus allows a **maximum of 2 administrator accounts**:
  1. `PRIMARY_ADMIN` (also holds `ADMIN` for compatibility with admin endpoints).
  2. Optional secondary `ADMIN` created via **Accounts & Audit → Administrators (Max 2)** (`/admin/accounts`).
- Backend-enforced protections:
  - Creating a 3rd administrator returns `409 ADMIN_LIMIT_REACHED`.
  - Only `PRIMARY_ADMIN` may create, disable/enable, or issue activation/recovery for admin accounts (`403 FORBIDDEN` for secondary `ADMIN`).
  - The last active `PRIMARY_ADMIN` cannot be disabled (`409 LAST_PRIMARY_ADMIN_PROTECTED`).
  - Secondary administrators are always created in `PENDING_ACTIVATION` state with no shared password and no role-promotion endpoint.
  - No public administrator signup endpoint exists.

## 5. First-Time College Setup Checklist
After signing in as `PRIMARY_ADMIN`, open **Setup Checklist** (`/admin/setup`) and complete:
1. Institution Information (name, code, address, contact email/phone, timezone `Asia/Kolkata`).
2. Academic Years, Departments, Semesters, Sections, and Subjects (`/admin/academics`).
3. Bulk Register Faculty (`/admin/import?mode=faculty`).
4. Bulk Register Students (`/admin/import?mode=students`).
5. Import, Auto-Resolve, and Publish Timetable (`/admin/timetable/upload`).

## 6. Health Checks, Logs & Monitoring
- Backend health: `GET /api/v1/health` (returns `UP` and DB status; actuator details hidden in `prod`).
- Nginx health: `GET /healthz`.
- Container logs:
  ```powershell
  docker compose --env-file .env.prod -f docker-compose.prod.yml logs --tail=200 backend
  docker compose --env-file .env.prod -f docker-compose.prod.yml logs --tail=200 frontend
  ```

## 7. Backup & Rollback Procedure
1. **Before every upgrade/migration**, run `scripts\backup-db.ps1` (specify production container/database as needed) and verify the `.dump` file size.
2. **Application Rollback (code/config only, schema unchanged):**
   ```powershell
   git checkout <previous-verified-tag-or-commit>
   docker compose --env-file .env.prod -f docker-compose.prod.yml up -d --build backend frontend
   ```
3. **Database Rollback (if a failed upgrade requires restoring data):**
   - Stop `backend` first so no writes occur during restore.
   - Test the dump first into a disposable drill DB using `scripts\restore-db.ps1 -BackupFile <file> -TargetDatabase smartcampus_restore_drill -CreateDatabaseIfMissing`.
   - After verifying counts and integrity, restore to the production database using explicit confirmation and restart `backend`.
   - Verify `/api/v1/health`, admin login, and key academic records.
