# SmartCampus — Self-Hosted OCR & Document Extraction Architecture

## 1. Self-Hosted Processing Pipeline
SmartCampus processes all timetable documents **locally** without external AI APIs (no Gemini, OpenAI, or third-party cloud OCR):

1. **Secure Ingestion (`SecureTimetableFileService`):** Magic-byte signature verification, SHA-256 checksum, path-traversal-safe UUID temporary storage, and CSV formula sanitization (`=`, `+`, `-`, `@`, `\t`, `\r`).
2. **Digital PDF Path (`TimetableDocumentExtractor` + Apache PDFBox `3.0.4`):**
   - Rejects encrypted PDFs cleanly.
   - Runs `PDFTextStripper` first (`setSortByPosition(true)`). Pages with `>= 40` characters bypass OCR completely for speed and accuracy.
3. **Scanned PDF & Image Path (`ImagePreprocessingService` + `Tess4JOcrEngine`):**
   - Renders scanned PDF pages at `200 DPI` via `PDFRenderer`, or decodes `PNG`, `JPEG`, and `WEBP` (via `com.twelvemonkeys.imageio:imageio-webp`).
   - Applies bounded resizing (`max 4096 px`), grayscale conversion, contrast stretching, 3×3 noise reduction, and Otsu adaptive thresholding.
   - Invokes **Tess4J (`5.14.0`)** when native Tesseract + `eng.traineddata` are available. If native Tesseract is absent on the host, the job completes with `MANUAL_FALLBACK` and a clear diagnostic warning while keeping the side-by-side document viewer and manual slot editor usable.
4. **Layout-Agnostic Parser & Matcher (`TimetableTextParser`, `TimetableDatabaseMatcher`):**
   - Supports row-wise day grids, column-wise day headers, and delimited slot lines.
   - Maps against PostgreSQL `subjects`, `faculty_assignments`, `classrooms`, `period_configurations`, and `timetable_aliases`.

## 2. Native OCR Installation Requirements
- **Windows Development:** Install Tesseract OCR (e.g., `C:\Program Files\Tesseract-OCR\`) with `eng.traineddata` in `tessdata`, or set `TESSERACT_DATAPATH` / `TESSDATA_PREFIX`.
- **Linux Docker Deployment:** Add `apt-get update && apt-get install -y tesseract-ocr tesseract-ocr-eng libtesseract-dev` to the backend container image and set `TESSERACT_DATAPATH=/usr/share/tesseract-ocr/5/tessdata`.
