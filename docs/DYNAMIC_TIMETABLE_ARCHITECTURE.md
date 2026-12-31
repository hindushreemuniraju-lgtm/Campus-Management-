# SmartCampus — Dynamic Timetable Architecture

- **Immutable Weekly Baseline:** `timetable_versions` and `timetable_entries` store the published weekly schedule and are never mutated by one-day class adjustments.
- **Date-Specific Overrides:** Accepted requests atomically insert `timetable_date_overrides` rows keyed by `(original_entry_id, override_date)` with a PostgreSQL partial unique index (`WHERE active = TRUE`) to prevent concurrent double-booking.
- **Read-Time Overlay:** `PortalTimetableService` loads active overrides for `[weekStart, weekEnd]` and overlays effective teacher, subject, period, and classroom onto `ScheduleSlotDto` (`adjusted = true`).
