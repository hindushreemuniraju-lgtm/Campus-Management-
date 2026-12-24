# SmartCampus — Notification API Guide

- **User Inbox & Preferences (`@PreAuthorize("isAuthenticated()")`):**
  - `GET /api/v1/notifications?unreadOnly=&category=&page=&size=`
  - `GET /api/v1/notifications/unread-count`
  - `PATCH /api/v1/notifications/{id}/read`
  - `POST /api/v1/notifications/read-all`
  - `GET /api/v1/notifications/preferences`, `PATCH /api/v1/notifications/preferences`
  - `POST /api/v1/notifications/push-devices`, `DELETE /api/v1/notifications/push-devices/{id}`
- **Admin Monitoring & Announcements (`@PreAuthorize("hasRole('ADMIN')")`):**
  - `GET /api/v1/admin/notifications/overview`, `/deliveries`, `/attempts`
  - `POST /api/v1/admin/notifications/{id}/retry`
  - `GET /api/v1/admin/announcements`, `POST`, `PATCH /{id}`, `POST /{id}/publish`
