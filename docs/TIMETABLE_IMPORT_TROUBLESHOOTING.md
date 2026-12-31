# SmartCampus — Timetable Import Troubleshooting Guide

- **0 slots extracted after OCR completes:** Use **Rotate** (`90°`/`180°`/`270°`) or **Crop Center Table** + **Reprocess** in the Original Source Document panel.
- **`MISSING_REQUIRED` or `UNRECOGNIZED` entries:** Click **Edit** on the highlighted row, map Subject / Faculty Assignment / Classroom / Period, and optionally check **Save Subject Alias** / **Save Faculty Alias** for future imports.
- **`Confirm & Publish` disabled:** At least one non-break entry is `UNRECOGNIZED`, `MISSING_REQUIRED`, or `CONFLICT`. Resolve all flagged rows or remove invalid rows first.
