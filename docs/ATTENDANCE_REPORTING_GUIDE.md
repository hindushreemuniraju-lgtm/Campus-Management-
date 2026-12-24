# SmartCampus — Attendance Reporting Guide

- **Admin Overview (`/admin/attendance`):** Live counts for `SUBMITTED` sessions, `DRAFT` registers, total submitted student marks, students with `Attendance Shortage` (`< 85%` overall or in any individual registered subject per VTU policy), and department-wise Recharts bar chart.
- **Exports:** CSV (`/api/v1/admin/attendance/reports/export/csv` with formula-injection protection) and Excel `.xlsx` (`/export/xlsx`), including `Status`, `ShortageSubjects`, and `BelowThreshold` columns, plus monochrome-friendly browser print.
- **Data Minimization:** Reports exclude password hashes, activation tokens, and guardian mobile numbers.
