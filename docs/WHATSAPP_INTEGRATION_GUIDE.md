# SmartCampus — WhatsApp Integration Guide

- **Adapter:** `WhatsAppNotificationProvider` (`smartcampus.notifications.whatsapp.enabled=false` by default).
- **Strict Policy:** Only official WhatsApp Cloud API integration is permitted (never WhatsApp Web automation).
- **Guardian Consent & Pre-Delivery Re-Check:** Only guardians with `parents.whatsapp_consent_given = true` are targeted. Before delayed delivery, `NotificationOutboxWorker` re-checks that the `AttendanceRecordEntity` is still `ABSENT` and the 24-hour correction window (`Asia/Kolkata` display, UTC storage) has not expired.
