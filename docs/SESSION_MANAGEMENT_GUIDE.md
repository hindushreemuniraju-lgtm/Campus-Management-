# SmartCampus — Session Management Guide

- **Server-Side Sessions:** `HttpSession` (`JSESSIONID`) with `HttpOnly=true`, `SameSite=Lax`, 30-minute idle timeout, `migrateSession()` fixation protection, and `maximumSessions(3)`.
- **No Auth Secrets in `localStorage`:** `localStorage` is used strictly for harmless appearance preferences (`smartcampus-palette`, `smartcampus-theme`).
- **CSRF:** Cookie `XSRF-TOKEN` + header `X-XSRF-TOKEN` required on all state-changing requests.
