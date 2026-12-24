# SmartCampus — Authentication Architecture

```mermaid
flowchart LR
    UI["React SPA<br/>(Login / Activate / Admin Import)"] -->|GET /api/v1/auth/csrf| CSRF["XSRF-TOKEN Cookie"]
    UI -->|POST /api/v1/auth/login + X-XSRF-TOKEN| RL["LoginRateLimiter"]
    RL --> AM["AuthenticationManager"]
    AM --> UDS["SmartCampusUserDetailsService<br/>(Normalized USN / Faculty / Admin ID)"]
    UDS --> BC["BCryptPasswordEncoder (12)"]
    AM -->|Success| SESS["HttpSession (HttpOnly, SameSite=Lax)"]
    AM -->|Audit| AUD["authentication_audit_logs"]
```

- **Separate Identity vs Academic Tables:** Passwords and roles live in `users`/`roles`/`user_roles`, never in `students` or `teachers`.
- **Administrator Bootstrap:** Configured via `SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED=true`, `BOOTSTRAP_ADMIN_ID`, and `BOOTSTRAP_ADMIN_PASSWORD` environment variables (never hardcoded).
