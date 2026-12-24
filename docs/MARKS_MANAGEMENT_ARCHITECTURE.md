# SmartCampus — Marks Management Architecture

```mermaid
flowchart TD
    ADMIN["Admin UI (/admin/assessment-policies, /admin/marks)"] --> APOL["AdminAssessmentPolicyController"]
    ADMIN --> AMK["AdminMarksController"]
    TEACHER["Teacher UI (/teacher/marks/*)"] --> TASS["TeacherAssessmentController"]
    TEACHER --> TIMP["TeacherMarksImportController"]
    STUDENT["Student UI (/student/marks)"] --> STMK["StudentMarksController"]

    APOL --> POLSVC["AssessmentPolicyService"]
    TASS --> MGMT["AssessmentManagementService"]
    TASS --> AMEND["MarksAmendmentService"]
    TIMP --> IMP["MarksImportService"]
    STMK --> PERF["AcademicPerformanceService"]
    AMK --> PERF
    AMK --> AMEND
    PERF --> CALC["MarksCalculationService + MarksCalculator"]
    POLSVC --> CALC
```

- **Modular Monolith:** All examination domain, persistence, calculation, import, amendment, and reporting components reside in `com.smartcampus.examination` with strict role and object-level authorization.
