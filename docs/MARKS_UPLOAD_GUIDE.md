# SmartCampus — Marks Upload Guide

- Supported formats: `.csv` and `.xlsx` (`MarksImportService`).
- Required headers: `usn`, `result_status` (`SCORED` or `ABSENT`), plus optional `marks_obtained` and `remarks`.
- Security: Formula cells and `=`, `+`, `@` prefixes are rejected; preview batches are persisted in `marks_upload_batches` with 30-minute expiry, teacher ownership checks, and single-use confirmation into `DRAFT` marks.
