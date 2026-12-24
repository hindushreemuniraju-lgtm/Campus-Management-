# SmartCampus — Java Design Patterns Guide (Phase 10)

- **Strategy Pattern:** `NotificationDeliveryProvider` implemented by `InAppNotificationProvider`, `EmailNotificationProvider`, `WhatsAppNotificationProvider`, and `PushNotificationProvider`.
- **Factory Pattern:** `NotificationProviderFactory` maps `NotificationChannel` enum keys to their active provider bean using `EnumMap`.
- **Transactional Outbox & Domain Event Facade:** `AcademicNotificationEventPublisher` + `NotificationOutboxService` decouple academic commits from external communication.
