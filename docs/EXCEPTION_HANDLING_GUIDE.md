# SmartCampus — Exception Handling Guide

- **Domain Exceptions (`com.smartcampus.common.exception`):**
  - `InvalidStudentDataException`
  - `DuplicateUsnException`
  - `StudentNotFoundException`
  - `InvalidAcademicEnrollmentException`
  - `InvalidSubjectException`
  - `InvalidFacultyAssignmentException`
- **Best Practices:** Unchecked `RuntimeException` subclasses for domain invariant violations; `GlobalExceptionHandler` translates exceptions into safe `ApiError` responses without leaking stack traces or PII.
- **Try-with-Resources:** Demonstrated in `learning/phase-02-core-java/ExceptionsAndResourcesDemo.java` using `BufferedReader`.
