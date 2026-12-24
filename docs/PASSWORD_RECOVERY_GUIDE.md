# SmartCampus — Password Recovery Guide

- `POST /api/v1/auth/forgot-password` always returns a generic `200 OK` message to prevent account enumeration.
- Only `ACTIVE` accounts receive a 30-minute single-use `SecureRandom` SHA-256 hashed token in `password_reset_tokens` (via mock delivery in dev; production channel awaits institutional configuration).
- `POST /api/v1/auth/reset-password` validates the token with `PESSIMISTIC_WRITE`, updates the BCrypt hash, and logs to `authentication_audit_logs`.
