# SmartCampus — Phase 6.3 OCR Processing Reliability Report

## 1. Root Cause Investigation (Stuck at `15%` / `PROCESSING` / `Method: Pending`)
1. **No Intermediate Progress or Early Method Persistence:** `IntelligentTimetableImportService.processJobInternal` set `15%` (`PROCESSING`) and left `extractionMethod` as `null` (`Pending`) until `extractor.extract(...)` completed at the end.
2. **Transaction Boundary Race (`retryJob` / `reprocessJob`):** `retryJob` was annotated `@Transactional` and submitted the worker to `executor` before the transaction committed, risking stale reads or row-lock contention.
3. **Uncaught `Throwable` / `Error`:** `processJobInternal` only caught `Exception`, so JVM `Error`s or linkage/memory failures could terminate the worker while leaving the DB row at `15%` `PROCESSING`.
4. **No Per-Job Timeout or Startup Recovery:** There was no worker timeout watchdog (`90s` default) and no `ApplicationReadyEvent` startup recovery for jobs interrupted by a server restart.
5. **Silent Frontend Polling Errors:** `AdminTimetableUploadPage.tsx` swallowed polling `.catch(() => {})` errors and recreated the `setInterval` on every `progressPercent` update.

## 2. Implemented Reliability Improvements
- **`IntelligentTimetableImportService.java` & `TimetableImportJobJpaRepository.java`:**
  - Added `ImportProgressCallback` reporting milestones (`22%` preprocessed, `32%` grid detection, `40%–85%` per-row/per-page OCR, `90%` DB matching, `100%` complete) and persisting `extractionMethod` early.
  - Added configurable `smartcampus.timetable.import-jobs.job-timeout-seconds` (`90s` default) with a daemon `ScheduledExecutorService` timeout watchdog (`EXTRACTION_TIMEOUT`).
  - Added `@EventListener(ApplicationReadyEvent.class)` `recoverInterruptedJobsOnStartup()` (marks interrupted `PROCESSING` jobs as `FAILED` with `EXTRACTION_INTERRUPTED`, re-queues `UPLOADED` jobs) and `@Scheduled(fixedDelay = 60000)` `recoverStalledJobs()`.
  - Removed `@Transactional` from `retryJob` and used `TransactionTemplate` before `submitWorker(...)` in `retryJob` and `reprocessJob`.
  - Changed `processJobInternal` to catch `Throwable` and check `Thread.currentThread().isInterrupted()` / cancellation between rows/pages.
- **`AdminTimetableUploadPage.tsx`:**
  - Scoped polling `useEffect` to `activeJobId` + `activeJobStatus`, surfaced consecutive polling failures, and added a manual **Refresh Status** button.

## 3. Timetable Extraction Accuracy Improvements
- **`TableGridDetector.java`:** Tightened `hasVerticalSegment` (`dx = -2..+2`, `0.58`) to stop faint artifacts from splitting `OOPJ`, and tuned `hasHorizontalSegment` (`0.34`) to preserve the `FRIDAY`/`SATURDAY` row border.
- **`TimetableTextParser.java`:** Enhanced `parseTimeRange` to handle multi-line `A.M`/`P.M` and OCR-garbled `To`/`1o` separators.
- **`TimetableDocumentExtractor.java`:** Added dynamic `timeHeaderRow` detection (handling full-width college banner rows above the `TIME/DAY` row and extracting `dept`/`room 109`), `col 0` merged-day recovery (`SATURDAY`), and adjacent split-cell merging (`or` + `PJ` -> `OOPJ` / `1BCS302`).

## 4. Verification Results
- **`RealCollegeTimetableOcrTest`:** `1/1 passed` (`37` slots extracted in `28,904 ms`; `SATURDAY` recovered, Thursday `1BCS302` merged `span=2`, period timings `09:00-09:55` through `15:50-16:45` and `room=109` populated).
- **Backend Regression Suite (`scripts\run-backend-tests.ps1`):** `51/51` passed (`0` failures, `0` errors, `0` skipped), including `IntelligentTimetableImportTest.recoversInterruptedJobsRetriesAsyncWithoutRaceAndParsesMultilineTimes`.
- **Frontend Checks (`scripts\run-frontend-checks.ps1`):** ESLint `0` errors/warnings, Vitest `33/33` passed across `12/12` files, `tsc -b && vite build` succeeded (`28.04s`).
- **Live Packaged JAR & Authenticated JPEG Upload:** **VERIFIED** — Live upload of the actual college timetable JPEG (`WhatsApp Image 2026-12-24 at 9.57.40 AM.jpeg`) through the authenticated administrator workflow completed and extracted **37 entries** (`SATURDAY`, Thursday `1BCS302`, `room=109`, and period timings populated). Unregistered faculty, subjects, classrooms, and periods were accurately flagged as unresolved for Phase 6.4 resolution.
