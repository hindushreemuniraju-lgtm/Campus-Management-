# SmartCampus — Unit Testing Guide (JUnit 5)

- **Test Suites Implemented:**
  - `HealthControllerTest` (`@WebMvcTest` + Mockito) — Phase 1 HTTP & security checks.
  - `StudentDomainTest` — valid student, empty USN, future DOB via fixed `Clock`, custom `UsnValidationPolicy`, `Person` equality, PII-safe `toString()`.
  - `AcademicStructureTest` — `AcademicPeriod`, `Semester` bounds, `Department`, `Subject`, `Teacher`, `FacultyAssignment`.
  - `AcademicCalculatorsTest` — `AttendanceCalculator` (cancelled classes excluded, 0 conducted, invalid inputs) and `MarksCalculator` (absent vs 0 marks).
  - `StudentDirectoryAndCollectionsTest` — Stream filtering/sorting/grouping, duplicate USN detection, generic `CrudMemoryRepository`.
  - `AttendanceDeadlinePreviewTest` — `23:59:59` allowed vs `24:00:00` locked using fixed `Clock`.
