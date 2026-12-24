# SmartCampus — Transactional Outbox Guide

- **Atomicity:** `NotificationOutboxService.enqueue` uses `Propagation.REQUIRED`, committing or rolling back in the exact same PostgreSQL transaction as the originating academic or authentication change.
- **At-Least-Once Processing & Realistic Guarantees:** `NotificationOutboxWorker` claims eligible rows with `PESSIMISTIC_WRITE`, recovers stale claims (`claim_expires_at <= now`), re-verifies attendance/expiry preconditions, and records delivery outcomes (`ACCEPTED` vs `DELIVERED` vs `SKIPPED` vs `RETRY_SCHEDULED` vs `FAILED`).
- **Idempotency:** Deterministic `deduplication_key` constraints prevent duplicate enqueues. External providers may still receive at-least-once retries on transient network timeouts.
