# SmartCampus — Email Integration Guide

- **Adapter:** `EmailNotificationProvider` (`smartcampus.notifications.email.enabled=false` by default).
- **Development/Test Behavior:** Runs in mock mode (`MockEmailProvider (Live Disabled)`), returning `ACCEPTED` (`mock-email-<id>`) without sending real emails or logging secrets.
- **Production Enablement:** Set `SMTP_EMAIL_ENABLED=true`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, and `SMTP_FROM_ADDRESS` via environment variables/secrets.
