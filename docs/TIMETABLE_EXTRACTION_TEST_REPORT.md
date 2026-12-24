# SmartCampus — Timetable Extraction Test Report (Phase 6.1)

## 1. Native OCR Environment (Verified)
- **Tesseract Binary:** `tesseract v5.4.0.20240606` (installed via `winget` `UB-Mannheim.TesseractOCR`)
- **Language Data:** `C:\Program Files\Tesseract-OCR\tessdata\eng.traineddata` (verified present)
- **Java Native Binding:** Tess4J `5.14.0` on Java `21.0.13.1` (`ocrEngine.isAvailable() == true`)

## 2. Actual Extraction Accuracy & Processing Times (`NativeOcrIntegrationTest`)

| Format | Method | Processing Time | Extracted Slots | Observed Accuracy & Behaviour |
| :--- | :--- | :--- | :--- | :--- |
| Digital PDF | `PDF_TEXT` | `545 ms` | `2 / 2` | **100% exact match** (`CS301`, `CS302` 2-period lab span, `FAC01`, `CR-101`, `READY_TO_PUBLISH`) |
| Scanned PDF (Image-only) | `PDF_OCR` | `823 ms` | `2 / 2` | Day, Period, Time, Subject (`CS301`, `CS302`), and Room (`CR-101`) 100% matched; `FAC01` OCR-read as `FACO1` (`O`/`0` substitution) → flagged `MISSING_REQUIRED` for admin review/alias |
| PNG Screenshot | `IMAGE_OCR` | `403 ms` | `2 / 2` | Day, Period, Time, Subject (`CS301`, `CS302`), and Room (`CR-101`) 100% matched; `FAC01` OCR-read as `FACO1` → flagged `MISSING_REQUIRED` |
| JPEG Photograph | `IMAGE_OCR` | `359 ms` | `2 / 2` | Day, Period, Time, Subject (`CS301`, `CS302`), and Room (`CR-101`) 100% matched; `FAC01` OCR-read as `FACO1` → flagged `MISSING_REQUIRED` |
| WEBP Image (`1x1` VP8L) | `IMAGE_OCR` | `147 ms` | `0` (minimal 1x1 test image) | Verified TwelveMonkeys `imageio-webp:3.12.0` decoding, preprocessing, and native Tess4J `5.4.0` execution |

## 3. Additional Automated Suites
- **`IntelligentTimetableImportTest`:** **3/3 passed** (multi-page PDF, break detection, alias resolution, atomic publish, magic-byte rejection, CSV formula sanitization, student `403` authorization, job cancellation).
- **`Phase6_1IntelligentImport.test.tsx` (Frontend Vitest):** **1/1 passed** (`33/33` total frontend tests passed across `12/12` files).
- **Phase 6.1 Java Learning Labs:** **5/5 passed** (`exit code 0`).
