# SmartCampus — Timetable Management Design

## 1. Capabilities
- Excel/CSV timetable upload by `ADMIN` with versioned `timetable_versions` and `effective_from` / `effective_to` dates.
- Supports regular lectures, laboratory sessions, lunch breaks, holidays, substitute lecturers, and cancelled classes.
- Generates concrete `class_sessions` linked to `attendance_submissions`.

## 2. Conflict Detection Rules
Before activating a timetable version, the backend validates:
1. **Lecturer Conflict:** Same lecturer assigned to two sections at overlapping `(day, start_time, end_time)`.
2. **Classroom Conflict:** Same classroom booked twice at overlapping times.
3. **Section Conflict:** Same `(department, semester, section)` scheduled for two subjects simultaneously.
4. **Duplicate Periods:** Duplicate `(section, day, period_number)`.
5. **Invalid Time Range:** `start_time >= end_time` or outside institutional hours.
