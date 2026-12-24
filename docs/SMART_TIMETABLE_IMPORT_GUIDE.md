# SmartCampus — Intelligent Timetable Import Guide (Phase 6.1)

## 1. Overview
The Intelligent Timetable Import module (`/admin/timetable/upload`) enables authorized administrators to upload existing institutional timetables as **digital PDFs, scanned PDFs, PNG screenshots, JPG/JPEG photographs, WEBP images, XLSX workbooks, or CSV files**.

Every upload follows a strict, auditable review workflow:
**Upload → Extract → Review → Map → Validate → Approve → Publish**

OCR or text extraction **never** directly publishes a timetable.

## 2. Supported Formats & Limits
- **Formats:** PDF (`.pdf`), PNG (`.png`), JPEG (`.jpg`, `.jpeg`), WEBP (`.webp` via TwelveMonkeys ImageIO), Excel (`.xlsx`), and CSV (`.csv`).
- **Validation:** Files are verified by **magic-byte signatures**, not file extensions alone.
- **Limits:** `10 MB` max file size (`TIMETABLE_IMPORT_MAX_BYTES`), `8` max PDF pages (`TIMETABLE_IMPORT_MAX_PAGES`), `4096 px` max image dimension (`TIMETABLE_IMPORT_MAX_IMAGE_DIM`), and `24 h` temporary file retention (`TIMETABLE_IMPORT_RETENTION_HOURS`).

## 3. Manual Review & Alias Workflow
1. Select or drag-and-drop a timetable file and (optionally) specify Academic Year, Department, Semester, Section, Effective Dates, and PDF page numbers.
2. Click **Extract Timetable**. Processing runs asynchronously on a bounded `ExecutorService`.
3. Inspect the **side-by-side Original Document Preview** alongside the **Editable Extracted Entries** table:
   - `EXACT_MATCH` (green): Matched exact database subject code, faculty assignment, classroom, and period.
   - `SUGGESTED_MATCH` (amber): Matched via normalized text, acronym, or similarity; requires administrator confirmation.
   - `UNRECOGNIZED` / `MISSING_REQUIRED` / `CONFLICT` (red): Must be resolved before **Confirm & Publish** is enabled.
   - `BREAK_IGNORED`: Lunch/short breaks excluded from teaching slots.
4. Click **Edit** on any row to map Subject, Faculty Assignment, Classroom, Period, Span (`1–4` periods for labs), or save reusable **Institution Aliases** (`timetable_aliases`).
5. Click **Save as Draft** to continue in the Phase 6 Timetable Editor, or **Confirm & Publish** to atomically publish and queue Phase 10 notifications.
