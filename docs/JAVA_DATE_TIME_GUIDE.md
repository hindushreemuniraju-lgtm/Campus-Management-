# SmartCampus — Java Date & Time API Guide

- **Core Classes:** `Instant` (UTC storage), `ZoneId.of("Asia/Kolkata")` (display), `LocalDate` (DOB & academic periods), `Duration.ofHours(24)` (attendance lock window), `Period` (age calculation), `Clock` (deterministic testing).
- **Strict 24-Hour Policy Preview (`AttendanceDeadlinePreview`):**
  - `lockInstant = submittedAtUtc.plus(Duration.ofHours(24))`
  - `isCorrectionAllowed = clock.instant().isBefore(lockInstant)` (strictly `< 24h`; at exact deadline it returns `false`).
- **Learning Lab:** `DateTimeAndClockDemo.java`.
