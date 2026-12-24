# SmartCampus — WhatsApp Parent Notification Design

## 1. Architecture: Transactional Outbox Pattern
- When attendance is confirmed with `ABSENT` records (or corrected `ABSENT -> PRESENT`), the service inserts rows into `notification_outbox` **inside the same database transaction**.
- A background worker polls `notification_outbox`, respects parent `consent_given = true`, enforces Meta WhatsApp Cloud API rate limits, retries transient failures with exponential backoff, and records receipts in `notification_logs`.
- **Ordering & Idempotency:** `idempotency_key` prevents duplicate sends; `sequence_order` ensures correction messages never overtake absence alerts.
- **Development Mode:** Uses a `MockNotificationProvider` logging to console/DB only. **Zero real WhatsApp messages are sent in Phase 1.**

## 2. Message Templates (Placeholders)
- **Absence Alert:** Includes student name, USN, subject, date, period, lecturer name, official lecturer contact, and exact `Asia/Kolkata` 24-hour correction deadline.
- **Correction Alert:** Confirms attendance was verified and updated from `Absent` to `Present` so the parent can disregard the prior alert.
