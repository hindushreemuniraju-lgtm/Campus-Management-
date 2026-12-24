# SmartCampus — Phase 2 Practice Exercises

1. **StringBuilder & Validation:** Extend `ArraysAndStringsDemo.java` to pad first names shorter than 3 letters with `X` (e.g., `Om` -> `OMX`).
2. **Custom Policy:** Write a `UsnValidationPolicy` implementation in a test that accepts `1MS26CS001` format and rejects others.
3. **Stream Grouping:** Add a method in `StudentDirectoryService` that counts students per `StudentStatus` using `Collectors.counting()`.
4. **Marks Boundary:** Write a JUnit 5 test in `AcademicCalculatorsTest` verifying fractional marks (`17.5 / 25` -> `70.00%`).
5. **Deadline Edge Case:** Test `AttendanceDeadlinePreview.isCorrectionAllowed` at `24 hours + 1 second` after submission.
