# SmartCampus — Railway + Vercel + Brevo SMTP Deployment & Admin Onboarding Guide

> **Launch Gate:** Do **not** provision paid Railway resources or launch publicly until you approve the monthly cost estimate and complete every staging verification check below.

## 1. Architecture & Target URLs (Populated After Provisioning)
| Layer | Host | Staging URL | Production URL |
|---|---|---|---|
| **Frontend (React/Vite SPA)** | Vercel | `https://<staging-app>.vercel.app` *(pending)* | `https://<custom-domain-or-prod>.vercel.app` *(pending)* |
| **Backend (Java 21 + Tesseract OCR)** | Railway (`backend/railway.toml`) | `https://<staging-backend>.up.railway.app` *(pending)* | `https://<prod-backend>.up.railway.app` *(pending)* |
| **Database (Clean PostgreSQL 16)** | Railway Postgres Plugin | Private internal network only | Private internal network only |
| **OCR Persistent Volume** | Railway Volume | Mounted at `/data/timetable-imports` | Mounted at `/data/timetable-imports` |
| **Email Relay** | Brevo SMTP | `smtp-relay.brevo.com:587` (STARTTLS) | `smtp-relay.brevo.com:587` (STARTTLS) |

## 2. Step-by-Step Provisioning (Zero Demo Data)

### A. Railway (PostgreSQL 16 + Persistent Volume + Spring Boot Backend)
1. Create a new Railway project (`smartcampus-staging` first, separate from production).
2. Add **PostgreSQL 16** (fresh empty database — **never** import the local `smartcampus` dev dump).
3. Add a service from GitHub repo `hindushreemuniraju-lgtm/Campus-Management-`:
   - **Root Directory:** `backend`
   - **Config:** automatically reads `backend/railway.toml` (`Dockerfile`, healthcheck `/api/v1/health`).
4. Attach a **Railway Persistent Volume** to the backend service:
   - **Mount Path:** `/data/timetable-imports`
5. Set Railway backend **Variables** (never commit secrets):
   ```env
   SPRING_PROFILES_ACTIVE=prod
   POSTGRES_HOST=${{Postgres.PGHOST}}
   POSTGRES_PORT=${{Postgres.PGPORT}}
   POSTGRES_DB=${{Postgres.PGDATABASE}}
   POSTGRES_USER=${{Postgres.PGUSER}}
   POSTGRES_PASSWORD=${{Postgres.PGPASSWORD}}
   HIKARI_MAX_POOL_SIZE=15
   HIKARI_MIN_IDLE=3
   TIMETABLE_IMPORT_TEMP_DIR=/data/timetable-imports
   CAMPUS_TIMEZONE=Asia/Kolkata
   ATTENDANCE_MIN_PERCENTAGE=85
   APP_FRONTEND_BASE_URL=https://<your-vercel-domain>
   CORS_ALLOWED_ORIGINS=https://<your-vercel-domain>
   SESSION_COOKIE_SECURE=true
   SESSION_COOKIE_SAME_SITE=lax
   SMARTCAMPUS_EXPOSE_DEV_TOKENS=false
   # Brevo SMTP (get SMTP key from Brevo -> SMTP & API -> SMTP)
   SMTP_EMAIL_ENABLED=true
   SMTP_HOST=smtp-relay.brevo.com
   SMTP_PORT=587
   SMTP_STARTTLS=true
   SMTP_SSL=false
   SMTP_USERNAME=<your-brevo-smtp-login>
   SMTP_PASSWORD=<your-brevo-smtp-key>
   SMTP_FROM_ADDRESS=<verified-sender-in-brevo>
   # One-time PRIMARY_ADMIN bootstrap (disable immediately after first login!)
   SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED=true
   BOOTSTRAP_ADMIN_ID=MAINADMIN
   BOOTSTRAP_ADMIN_EMAIL=<principal-official-email>
   BOOTSTRAP_ADMIN_PASSWORD=<strong-unique-temporary-password>
   BOOTSTRAP_ADMIN_REQUIRE_PASSWORD_CHANGE=true
   ```
   *(Verify the sender domain or sender email inside Brevo before testing activation emails; Brevo's free tier allows 300 emails/day with "Sent with Brevo" footer.)*

### B. Vercel (Frontend SPA + Same-Origin `/api/` Proxy)
1. Import `hindushreemuniraju-lgtm/Campus-Management-` in Vercel with **Root Directory = `frontend`**.
2. Add the same-origin proxy rewrite to `frontend/vercel.json` once the Railway HTTPS URL is created (keeps cookies first-party `SameSite=Lax` on Safari/iOS):
   ```json
   { "source": "/api/:path*", "destination": "https://<your-railway-backend>.up.railway.app/api/:path*" }
   ```
   Leave `VITE_API_BASE_URL` unset (or `/api/v1`).

## 3. Administrator Onboarding Guide (Max 2 Admins)
1. **First Login & Bootstrap Lock:**
   - Open `https://<your-vercel-domain>/login`.
   - Sign in with `BOOTSTRAP_ADMIN_ID` and `BOOTSTRAP_ADMIN_PASSWORD`.
   - SmartCampus forces an immediate password change on first login (`/change-password`).
   - Return to Railway Variables, set `SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED=false`, clear `BOOTSTRAP_ADMIN_PASSWORD`, and redeploy the backend. Even if left enabled, `system_bootstrap_state` permanently blocks re-running bootstrap.
2. **Complete First-Time Setup (`/admin/setup`):**
   1. Save Institution Information (official name, code, address, email/phone, timezone `Asia/Kolkata`).
   2. Create Academic Years, Departments, Semesters, Sections, and Subjects (`/admin/academics`).
   3. Configure Classrooms (`/admin/classrooms`) and Periods/Breaks (`/admin/periods`).
   4. Bulk Register Faculty (`/admin/import?mode=faculty`) — sends 7-day activation emails via Brevo.
   5. Bulk Register Students (`/admin/import?mode=students`) — sends 7-day activation emails via Brevo.
   6. Import, Auto-Resolve, and Publish Timetable (`/admin/timetable/upload`).
3. **Optional Secondary Administrator (`ADMIN`, Max 2 Total):**
   - Open **Accounts & Audit → Administrators (Max 2)** (`/admin/accounts`).
   - Create at most 1 secondary `ADMIN` with an official email address (account starts in `PENDING_ACTIVATION` and receives a Brevo activation email).
   - Backend enforces max 2 admins (`409 ADMIN_LIMIT_REACHED`), blocks secondary admins from managing admins (`403 FORBIDDEN`), and protects the last active `PRIMARY_ADMIN` (`409 LAST_PRIMARY_ADMIN_PROTECTED`).

## 4. Production Security Audit Summary (Pre-Deploy Verified)
- **Secret scan (`git grep`):** `0` hardcoded API keys, Brevo keys, private keys, or DB passwords with URLs.
- **Public endpoints (`SecurityConfig.java`):** limited to `GET /api/v1/health`, `GET /api/v1/auth/csrf`, `POST /api/v1/auth/{login,activate,activation/resend,forgot-password,reset-password}`, and `GET /actuator/{health,info}`. All other API routes require authentication; Swagger/OpenAPI endpoints are disabled in `application-prod.yml`.
- **Dev tokens disabled in `prod`:** `SMARTCAMPUS_EXPOSE_DEV_TOKENS=false` hides raw activation/recovery tokens from API responses and returns `403 FEATURE_DISABLED` on `/email-preview`.
- **Production `localhost` audit:** fixed `frontend/src/services/healthService.ts` to match `apiClient.ts` (`import.meta.env.PROD ? '/api/v1' : 'http://localhost:8080/api/v1'`).
- **Session & cookie hygiene:** `HttpOnly`, `Secure=true`, `SameSite=lax` (with Vercel rewrite proxy), CSRF cookie rotation, session fixation migration, server-side error stacktraces hidden.
- **Post-delivery token purge:** both `ACCOUNT_INVITATION` and `PASSWORD_RESET` outbox rows purge raw URLs/tokens/HTML bodies after delivery.
- **Local DB preserved:** latest local backup at `backups/smartcampus_20261231_103636.dump`.

## 5. Staging E2E Verification Checklist (Before Public Launch)
- [ ] Clean Railway Postgres contains `4` roles (`STUDENT`, `TEACHER`, `ADMIN`, `PRIMARY_ADMIN`) and `0` demo rows.
- [ ] `PRIMARY_ADMIN` login, forced password change, bootstrap lock, and max-2 admin check pass.
- [ ] Brevo SMTP sends real **account activation** and **password recovery** emails; links work once and tokens are purged from `notification_outbox`.
- [ ] Timetable template download works (`/api/v1/admin/timetables/import/template` and `/templates/csv`).
- [ ] OCR timetable upload persists in `/data/timetable-imports` across a container restart; Auto Resolve assigns faculty cleanly and publishes.
- [ ] Faculty attendance marking (VTU 85% + 24h lock), student attendance view, and internal marks work end-to-end.
- [ ] HTTPS cookies, CORS, CSRF, and logout invalidation verified in browser.
