# SmartCampus — Attendance & Timetable Integration

Every `AttendanceSessionEntity` binds to a published `TimetableEntryEntity`:
- `timetableEntry.timetableVersion.status == PUBLISHED`
- `classDate` between `effectiveFrom` and `effectiveTo`
- `classDate.getDayOfWeek() == timetableEntry.dayOfWeek`
- `timetableEntry.period.periodType == TEACHING`
- `classDate <= today` (in `Asia/Kolkata`) and `nowTime >= scheduledStartTime` when `classDate == today`
- Historical `student_enrollments` on `classDate` (`enrolledOn <= classDate` and `endedOn IS NULL OR endedOn >= classDate`) determine the roster.
