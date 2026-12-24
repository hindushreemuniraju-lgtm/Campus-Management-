# SmartCampus — Timetable Upload Guide

```mermaid
flowchart LR
    A["1. Select CSV or .xlsx"] --> B["2. Check size, extension & headers"]
    B --> C["3. Reject spreadsheet formulas (=, +, -, @)"]
    C --> D["4. Validate academic refs, periods, rooms & assignments"]
    D --> E["5. Run TimetableConflictService (cross-row + published)"]
    E --> F["6. Preview errors & conflicts"]
    F -->|Zero errors & conflicts| G["7. Confirm -> Save as DRAFT"]
    G --> H["8. Review & Publish explicitly"]
```

## Required Columns
`academic_year, department_code, semester, section, day_of_week, period_number, subject_code, faculty_id, classroom_code, class_type`

- Sample CSVs: [`timetable_sample.csv`](file:///c:/CAMPUS%20MANAGEMENT/docs/templates/timetable_sample.csv) and [`timetable_demo_sample.csv`](file:///c:/CAMPUS%20MANAGEMENT/docs/templates/timetable_demo_sample.csv).
- Upload size and row limits are configurable in `application.yml` (`smartcampus.timetable.upload.max-file-bytes` and `max-rows`).
