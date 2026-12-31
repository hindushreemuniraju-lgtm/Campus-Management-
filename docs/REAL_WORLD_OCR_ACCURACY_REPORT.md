# SmartCampus — Real-World OCR Accuracy Report (Phase 6.2 & Phase 6.3)

## 1. Real College Timetable JPEG (`WhatsApp Image 2026-12-24 at 9.57.40 AM.jpeg`, 362 KB)
- **Processing Time (`RealCollegeTimetableOcrTest`):** `28,904 ms` (`~28.9 s`)
- **Total Extracted Slots:** `37` (Monday–Saturday, including `SATURDAY` row recovery)
- **Header & Timing Extraction:**
  - `dept`: `COMPUTER SCIENCE & ENGINEERING`
  - `room`: `109` (`Lecture Hall: 109` propagated across slots)
  - Period timings parsed (`09:00-09:55`, `09:55-10:50`, `11:10-12:05`, `13:00-14:00`, `14:00-14:55`, `14:55-15:50`, `15:50-16:45`) via dynamic `timeHeaderRow` detection and multi-line `A.M`/`P.M` parsing.
- **Legend & Abbreviation Resolution:**
  - `PDS` -> `1BCS301` (`Mrs. Ayesha Khanam`)
  - `DS` -> `1BCS305` (`Mrs. Mamatha L`)
  - `DD&CO` -> `1BCS303` (`Mrs. Sneha SR`)
  - `OS` -> `1BCS304` (`Mrs. Rashmi N`)
  - `OOPJ` (including Thursday split merge & handwritten Mon/Wed/Sat cells) -> `1BCS302` (`Mr. Chethan M S`)
  - `NSS` -> `1BNSS309` (`Mrs. Rashmi N`)
  - Merged labs/activities detected: `DS LAB (KGJ + KGM)`, `OOPJ LAB (MSC+PTS)`, `GIT LAB (RS+PD)`, `DEPT ACTVITY`, `Community Project`.

## 2. Synthetic & Multi-Format Suite (`NativeOcrIntegrationTest`)
- Multi-page Digital PDF (`2` pages, merged lab `P4-P5`, `SHORT BREAK`, `LUNCH BREAK`): `5/5` slots (`100%` `READY_TO_PUBLISH`).
- Scanned PDF, PNG, JPEG, and WEBP: verified end-to-end (`1/1 passed`).
