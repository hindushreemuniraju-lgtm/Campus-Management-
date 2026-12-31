# SmartCampus — Option A Deployment Guide (Vercel Frontend + Persistent Container Backend + PostgreSQL 16)

## 1. Architecture
- **Frontend:** `frontend/` deployed on **Vercel** (`frontend/vercel.json` with SPA fallback + security headers).
- **Backend:** `backend/Dockerfile` (`eclipse-temurin:21-jre-alpine` + `tesseract-ocr` + `tesseract-ocr-data-eng`) running as an **always-on persistent container** (keeps `HttpSession` state, `@Scheduled` outbox/reminder workers, and async OCR queue reliable).
- **Persistent File Storage:** Mount a persistent volume at `/data/timetable-imports` (`TIMETABLE_IMPORT_TEMP_DIR=/data/timetable-imports`).
- **Database:** Separate, clean **PostgreSQL 16** database (never copy the local dev DB). Flyway `V1`–`V18` runs automatically on startup with zero demo data.
- **Email Delivery:** Real Spring Mail SMTP (`spring-boot-starter-mail`) wired in `EmailNotificationProvider.java` (disabled until `SMTP_EMAIL_ENABLED=true` and SMTP secrets are configured). Both `ACCOUNT_INVITATION` and `PASSWORD_RESET` emails send branded HTML links and purge sensitive tokens/HTML after delivery.

## 2. Recommended Cookie & Routing Pattern (Same-Origin Proxy)
Prefer adding a Vercel rewrite pointing `/api/:path*` to your HTTPS backend origin so cookies remain **first-party `SameSite=Lax`** (avoids Safari/iOS third-party cookie blocking):

```json
{
  "rewrites": [
    { "source": "/api/:path*", "destination": "https://<YOUR_BACKEND_HOST>/api/:path*" },
    { "source": "/(.*)", "destination": "/index.html" }
  ]
}
```
With this rewrite:
- Set `VITE_API_BASE_URL=/api/v1` (default in prod).
- Set `SESSION_COOKIE_SAME_SITE=lax` and `SESSION_COOKIE_SECURE=true`.
- Set `CORS_ALLOWED_ORIGINS=https://<your-vercel-domain>` and `APP_FRONTEND_BASE_URL=https://<your-vercel-domain>`.

*(If calling the backend cross-origin directly instead of proxying, set `VITE_API_BASE_URL=https://<YOUR_BACKEND_HOST>/api/v1` and `SESSION_COOKIE_SAME_SITE=none` + `SESSION_COOKIE_SECURE=true`.)*

## 3. Required Environment Variables (Set in Host Secret Stores — Never Commit)
- `SPRING_PROFILES_ACTIVE=prod`
- `POSTGRES_HOST`, `POSTGRES_PORT` (`5432`), `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`
- `HIKARI_MAX_POOL_SIZE=15`, `HIKARI_MIN_IDLE=3`
- `TIMETABLE_IMPORT_TEMP_DIR=/data/timetable-imports`
- `APP_FRONTEND_BASE_URL`, `CORS_ALLOWED_ORIGINS`
- `SESSION_COOKIE_SECURE=true`, `SESSION_COOKIE_SAME_SITE=lax` (or `none` if cross-origin)
- `SMARTCAMPUS_EXPOSE_DEV_TOKENS=false` (enforced in `application-prod.yml`)
- **First startup ONLY:** `SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED=true`, `BOOTSTRAP_ADMIN_ID`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD` (`BOOTSTRAP_ADMIN_REQUIRE_PASSWORD_CHANGE=true`). After signing in and changing the password, set `SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED=false` and clear `BOOTSTRAP_ADMIN_PASSWORD`.
- **Real SMTP Email:** `SMTP_EMAIL_ENABLED=true`, `SMTP_HOST`, `SMTP_PORT` (`587` STARTTLS or `465` SSL), `SMTP_STARTTLS` (`true`/`false`), `SMTP_SSL` (`false`/`true`), `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM_ADDRESS`.

## 4. Staging Verification Checklist (Required Before Public Production Approval)
1. Confirm clean DB contains `4` roles (`STUDENT`, `TEACHER`, `ADMIN`, `PRIMARY_ADMIN`) and `0` demo rows.
2. Verify `PRIMARY_ADMIN` bootstrap, forced password change on first login, bootstrap lock (`system_bootstrap_state`), and max-2 admin enforcement (`ADMIN02` created in `PENDING_ACTIVATION`).
3. Verify real SMTP email delivery for **account activation** and **password recovery** (check inbox delivery, click one-time link, confirm token purged from `notification_outbox`).
4. Verify HTTPS, session persistence across refresh/navigation, CSRF rotation, and logout invalidation.
5. Verify timetable import (with `/data/timetable-imports` volume surviving container restart), faculty assignments, timetable publication, attendance marking (VTU 85% + 24h lock), and internal marks end-to-end.
6. Confirm local dev database (`smartcampus`) remains untouched and backed up (`backups/smartcampus_20261231_103636.dump`).

## 5. Known Code Note
- [AdminTimetableUploadPage.tsx](file:///c:/CAMPUS%20MANAGEMENT/frontend/src/pages/admin/AdminTimetableUploadPage.tsx) line 1719 opens `/admin/timetables/import/template` for the legacy CSV template button, which has no matching backend route yet (only teacher/assignment import templates exist). Address before advertising legacy spreadsheet template downloads.
