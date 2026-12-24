# SmartCampus — Assessment Database Design (Flyway V11)

```mermaid
erDiagram
    assessment_policies ||--o{ assessment_components : "has"
    assessment_policies ||--o{ assessments : "governs"
    assessment_components ||--o{ assessments : "maps_to"
    assessments ||--o{ assessment_marks : "contains"
    assessment_marks ||--o{ marks_amendment_audit : "audits"
    assessments ||--o{ marks_upload_batches : "receives"
```

- `assessment_policies`: Versioned policy per `(academic_year_id, department_id, subject_type)` with partial unique index `uq_active_assessment_policy_context` ensuring at most one `ACTIVE` policy per context.
- `assessment_components`: Ordered policy components (`INTERNAL_TEST`, `ASSIGNMENT`, `QUIZ`, `LABORATORY`, `SEMINAR`, `OTHER`).
- `assessments`: Lecturer-owned assessment scoped to `faculty_assignment_id`, `section_id`, `subject_id`, and `assessment_status` (`DRAFT`, `PUBLISHED`, `ARCHIVED`).
- `assessment_marks`: Student marks row with `result_status` (`UNMARKED`, `SCORED`, `ABSENT`), `raw_marks`, `original_published_marks`, and `original_published_status`.
- `marks_amendment_audit`: Append-only amendment log.
- `marks_upload_batches`: Persistent, restart-safe upload preview batches with `expires_at` and ownership enforcement.
- **Triggers:** `trg_protect_published_assessment` and `trg_protect_published_marks` prevent deleting published assessments/marks or mutating original published snapshots.
