# Phase 6 Manual Test Guide

## Prerequisites
- PostgreSQL (`smartcampus-postgres`) running with Flyway `V1`–`V8`
- Backend running on `http://localhost:8080`
- Frontend running on `http://localhost:5173`
- Existing `ADMIN01` account (`ACTIVE`)

## Walkthrough
1. Login as `ADMIN01` at `http://localhost:5173/login`.
2. Open `/admin/classrooms` and create classroom `C-301` (`CLASSROOM`, capacity `60`) and `LAB-1` (`LABORATORY`, capacity `30`).
3. Open `/admin/periods` and configure teaching periods (e.g., `09:00–10:00`, `10:00–11:00`) and a break (`11:00–11:15`, `BREAK`).
4. Ensure an active faculty assignment exists under `/admin/assignments`.
5. Open `/admin/timetable/upload`, download the CSV/Excel template (or use `docs/templates/timetable_sample.csv`), preview, and confirm to save as `DRAFT`.
6. Verify a student in that section sees `Timetable Not Published Yet` at `/student/timetable` while the version is `DRAFT`.
7. Open `/admin/timetable/{id}`, click **Validate**, then **Publish Timetable**.
8. Login as the assigned lecturer and verify `/teacher/timetable` (weekly/daily toggle, week navigation, CSV export, print) and `/teacher/dashboard`.
9. Login as the student and verify `/student/timetable` (weekly/daily toggle, break row, live/next indicator, CSV export, print) and `/student/dashboard`.
10. Test all 7 color palettes (`Deep Teal & Porcelain` default) and Light/Dark/System modes across desktop and mobile viewports.
