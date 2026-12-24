# Phase 7 Manual Test Guide

## Prerequisites (Fictional Development Records)
- Active fictional lecturer account (e.g. `FAC101`), active fictional student(s) enrolled in the section, valid faculty assignment, active teaching period, active classroom, and a **PUBLISHED** timetable entry covering today or a recent date within `allow-late-initial-days`.

## Walkthrough
1. Login as the fictional lecturer at `http://localhost:5173/login`.
2. Open `/teacher/attendance`, select the class date, and click **Open Attendance Register**.
3. Mark some students `PRESENT` and some `ABSENT` (or test **Mark All Present (Full Roster)** and USN/name filtering).
4. Click **Review & Submit**, verify totals, and click **Confirm & Submit**.
5. Confirm the register becomes read-only with the recorded submission timestamp.
6. Login as the fictional student and verify `/student/attendance` and `/student/dashboard` show the persisted percentage and history.
7. Login as `ADMIN01` or `ADMIN02` and verify `/admin/attendance` (overview, report table, CSV/Excel download, print) with no edit controls.
8. Test mobile layouts and all 7 UI palettes (`Deep Teal & Porcelain` default).
