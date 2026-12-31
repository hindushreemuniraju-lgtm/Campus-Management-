# SmartCampus — Security Audit Report (Phase 11)

## 1. Audit Scope
Local-only OWASP-aligned review of authentication, authorization, session management, CSRF, CORS, file uploads, error handling, Actuator exposure, and dependency/secret hygiene.

## 2. Findings Table

| Finding | Severity | Evidence / Affected Component | Remediation Applied | Status | Remaining Risk |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Cross-tab shared `JSESSIONID` caused stale role UI & `403` on `/teacher/marks` | **High** | `AuthContext.tsx`, `apiClient.ts`, `TeacherMarksPage.tsx` | Added `BroadcastChannel('smartcampus-auth')` + `403 FORBIDDEN` `/auth/me` re-sync; fixed `TeacherMarksPage` error vs empty state | **VERIFIED** (Vitest) | Multi-account simultaneous testing in one browser requires separate profiles/incognito |
| Notification polling reset Tomcat `lastAccessedTime`, keeping idle sessions alive | **Medium** | `AbsoluteSessionLifetimeFilter.java` | Added `SMARTCAMPUS_LAST_USER_ACTIVITY_AT` tracking ignoring `/notifications/unread-count` & `/auth/session-status` | **VERIFIED** (Filter + Unit/Integration) | Needs live 60-min idle manual check |
| Missing security response headers & unrestricted `/actuator` wildcard | **Medium** | `SecurityConfig.java`, `application.yml` | Added CSP (`frame-ancestors 'self' http://localhost:5173`), `Referrer-Policy`, `Permissions-Policy`, `SAMEORIGIN`; `/actuator/**` restricted to `ADMIN` | **VERIFIED** | Tighten CSP `frame-ancestors` to production domain in Phase 12 |
| Image decompression bomb hazard before dimension bounds check | **Medium** | `ImagePreprocessingService.java` | Added `ImageReader.getWidth(0)`/`getHeight(0)` pre-decode check (`<= 10000x10000`, `<= 40M px`) | **VERIFIED** | OCR worker isolation in separate OS container deferred to Phase 12 |
| 5 dev-only `npm audit` findings (`parse5` / build tooling) | **Low** | `frontend/package-lock.json` | Verified `npm audit --omit=dev` reports **0 production vulnerabilities** | **VERIFIED** | Monitor dev toolchain updates cleanly |
