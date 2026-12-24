# SmartCampus — Notification Security Guide

- **Authorization:** Every inbox/read/preference endpoint scopes queries strictly to `principal.getUserId()`. Cross-user `markRead` returns `404`. Admin monitoring & announcements require `ROLE_ADMIN`.
- **Redaction:** `AdminNotificationController` masks contacts (`NotificationCentreService.maskContact`), redacts security subjects, and omits `payloadJson`.
- **Browser Privacy:** Confidential notifications are never cached in `localStorage` or service workers.
