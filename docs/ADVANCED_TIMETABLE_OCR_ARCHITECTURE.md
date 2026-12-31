# SmartCampus — Advanced Timetable OCR Architecture (Phase 6.2)

1. **Pre-Decode Guard:** `ImageReader` inspects dimensions (`<= 10000x10000`, `<= 40M px`) before pixel allocation.
2. **Preprocessing:** Optional user `CropRegion` + `rotationDegrees` -> bicubic upscale (`>= 2000 px` width) -> grayscale -> contrast stretch -> 3×3 blur -> Otsu binarization -> projection-profile auto-deskew.
3. **Grid Detection (`TableGridDetector`):** Horizontal (`>= 35%` ink) and vertical (`>= 30%` ink) line detection + missing-border checks for merged `colSpan` and `rowSpan` cells.
4. **Region & Cell OCR (`TimetableDocumentExtractor` + `Tess4JOcrEngine`):**
   - Header above table -> `ExtractedMetadata` + default room hint.
   - Legend below table -> `DocumentLegendParser` (course code, course name abbreviations, staff initials).
   - Each cell cropped with inner padding (`<= 5 px`) -> `Tess4JOcrEngine` (`--psm 6`) -> matched via legend + `TimetableDatabaseMatcher`.
5. **Borderless Fallback:** Falls back to whole-page `--psm 6` + `TimetableTextParser` when no drawn grid is found.
