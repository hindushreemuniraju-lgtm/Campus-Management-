# SmartCampus — Password Security Guide

- **Hashing vs Encryption:** Passwords are one-way hashed with `BCryptPasswordEncoder(12)` (adaptive work factor + per-password random salt). Plaintext passwords are never stored, logged, or exported.
- **Password Policy (`PasswordPolicyValidator`):** Minimum 8 characters, maximum 72 UTF-8 bytes (avoiding silent BCrypt truncation), rejects common weak passwords while allowing passphrases and password managers.
- **Session Invalidation:** Changing password via `POST /api/v1/auth/change-password` invalidates the active `HttpSession`.
