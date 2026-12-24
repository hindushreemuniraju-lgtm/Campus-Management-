# SmartCampus — Push Notification Architecture (Phases 10 & 13)

- **Backend Readiness:** `PushDeviceRegistrationEntity` (`push_device_registrations`, SHA-256 hashed device tokens, revocable by owner) + `PushNotificationProvider` (mocked until Phase 13).
- **Frontend Readiness:** `frontend/src/utils/platform.ts` exposes `getPushNotificationBridge()` without installing Capacitor packages during Phase 10.
- **Privacy Rule:** Future lock-screen push payloads must never expose private marks, attendance percentages, or account recovery secrets.
