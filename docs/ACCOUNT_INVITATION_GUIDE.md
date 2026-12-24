# SmartCampus — Automated Account Invitation & Recovery Guide

- **Token Lifecycle:** `AuthService.issueActivationToken` invalidates any prior unconsumed tokens for that user (`invalidateActiveTokensForUser`), stores only the SHA-256 hash (`account_activation_tokens`), and enqueues `ACCOUNT_INVITATION` (`EMAIL`) in the same transaction.
- **Secret Protection:** Raw activation/reset tokens are never stored in `notifications`, `notification_audit_logs`, or `admin/notifications/deliveries`, and administrators cannot manually retry `mandatorySecurity` outbox items.
- **Enumeration Prevention:** `requestPasswordReset` always returns a generic response regardless of whether the identifier exists or is active.
