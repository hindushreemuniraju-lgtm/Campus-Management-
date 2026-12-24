# SmartCampus — Notification Database Design (Flyway V12)

```mermaid
erDiagram
    notifications ||--o{ notification_recipients : "delivers_to"
    notification_outbox ||--o{ notification_delivery_attempts : "logs"
    users ||--o{ notification_recipients : "reads"
    users ||--o{ notification_preferences : "configures"
    users ||--o{ push_device_registrations : "registers"
    campus_announcements }o--o| departments : "targets"
    campus_announcements }o--o| semesters : "targets"
    campus_announcements }o--o| sections : "targets"
```

- `notification_templates`: Versioned channel templates (`ACCOUNT_INVITATION_EMAIL`, `PASSWORD_RESET_EMAIL`, `ATTENDANCE_ABSENT_WHATSAPP`).
- `notifications` & `notification_recipients`: Normalized inbox content + per-user `read_at` state.
- `notification_outbox`: Persistent transactional outbox with `deduplication_key` (`UNIQUE`), `delivery_status`, `attempt_count`, `next_attempt_at`, `claimed_by`, `claim_expires_at`, and `expires_at`.
- `notification_delivery_attempts`: Immutable per-attempt execution log.
- `notification_preferences`: Channel × Category opt-in/out (`SECURITY` mandatory).
- `campus_announcements`, `notification_audit_logs`, `push_device_registrations`.
