# SmartCampus — Marks Amendment Security & API Guide

- **Read-Only Default (`smartcampus.marks.amendment-enabled: false`):** Published assessment marks remain read-only until an institutional amendment policy is explicitly configured.
- **Authorized Amendment (`smartcampus.marks.amendment-enabled: true`):** Only the originally responsible active lecturer may amend a published mark, with mandatory reason, full numerical validation, immutable `original_published_marks`, and an append-only row in `marks_amendment_audit`.
- **APIs:**
  - Admin: `/api/v1/admin/assessment-policies/**`, `/api/v1/admin/marks/{overview,assessments,reports,students/{id},audit,reports/export/csv,reports/export/xlsx}`
  - Teacher: `/api/v1/teacher/assessments/**`, `/api/v1/teacher/assessments/{id}/import/{template/csv,template/xlsx,preview,confirm}`
  - Student: `/api/v1/student/marks/{summary,subjects,history,assessments/{id}}`
