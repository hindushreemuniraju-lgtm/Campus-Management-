# SmartCampus — Notification Retry & Failure Guide

- **Exponential Backoff with Jitter:** `NotificationOutboxWorker.computeNextRetry` computes `min(15s * 2^(attempt-1), 3600s) + boundedJitter`.
- **Preconditions & Expiry:** Expired notifications, disabled user preferences, and already-corrected attendance absences are marked `SKIPPED` rather than delivered stale.
- **Safe Admin Retry:** `POST /api/v1/admin/notifications/{id}/retry` rejects retrying delivered, mandatory-security, or expired items.
