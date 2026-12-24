# SmartCampus — PDF, Image & Screenshot Import Guide

## 1. Supported Timetable Layouts
- **Delimited / Structured Tables:** Rows formatted as `DAY | PERIOD | TIME | SUBJECT | FACULTY | ROOM | TYPE`.
- **Row-Wise Day Grids:** First column contains `MON`–`SAT` and subsequent columns represent periods/slots.
- **Column-Wise Day Grids:** Header row contains `MON`–`SAT` columns and each row represents a period/time slot.
- **Multi-Period Labs & Breaks:** Lab spans (`P4-P5`, `14:00-16:00`, `2 HRS`) set `spanPeriods >= 2`; `LUNCH BREAK`, `SHORT BREAK`, `TEA BREAK`, and `RECESS` are classified as `BREAK_IGNORED`.

## 2. Best Practices for Photographs & Screenshots
- Capture the full timetable grid clearly without cropping day headers or period times.
- Avoid heavy shadows or glare; dark text on light paper yields the best Otsu binarization results.
- For multi-page PDFs, use the **PDF Pages** filter (e.g., `1` or `1-2`) to target only the relevant section.

## 3. Troubleshooting
- **`Unsupported or corrupted file format` (HTTP 415):** File magic bytes do not match PDF, PNG, JPEG, WEBP, XLSX, or UTF-8 CSV.
- **`Encrypted or password-protected PDF`:** Remove password protection before uploading.
- **`Native Tesseract OCR ... is not installed on this host`:** Digital PDFs, XLSX, and CSV continue working automatically; for scanned PDFs/images, install Tesseract OCR or map slots manually using the side-by-side preview.
