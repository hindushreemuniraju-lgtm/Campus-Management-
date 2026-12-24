# SmartCampus — Notification Architecture (Phase 10)

```mermaid
flowchart TD
    AUTH["AuthService\n(Invitation / Reset)"] --> PUB["AcademicNotificationEventPublisher"]
    ATT["AttendanceSessionService &\nAttendanceCorrectionService"] --> PUB
    TT["TimetableManagementService"] --> PUB
    MK["AssessmentManagementService"] --> PUB
    ANN["AnnouncementService"] --> OUT["NotificationOutboxService\n(Same DB Transaction)"]
    PUB --> OUT
    OUT --> TBL["notification_outbox\n(PostgreSQL)"]
    WRK["NotificationOutboxWorker\n(Pessimistic Claim + Preconditions)"] --> TBL
    WRK --> FAC["NotificationProviderFactory"]
    FAC --> INAPP["InAppNotificationProvider\n(notifications + notification_recipients)"]
    FAC --> EMAIL["EmailNotificationProvider\n(Mock by default; SMTP optional)"]
    FAC --> WA["WhatsAppNotificationProvider\n(Mock by default; Cloud API optional)"]
    FAC --> PUSH["PushNotificationProvider\n(Mock by default; Phase 13 mobile)"]
```

- **Failure Isolation:** External delivery never runs inside academic transactions. A WhatsApp or SMTP outage cannot roll back committed attendance, timetable, or marks transactions.
