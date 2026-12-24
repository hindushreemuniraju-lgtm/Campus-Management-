# SmartCampus — Marks Publication Guide

- Explicit two-step validate (`POST /validate`) + publish (`POST /publish`) workflow.
- Rejects any register containing `UNMARKED` rows.
- Acquires `PESSIMISTIC_WRITE` lock, checks optimistic `version`, snapshots `original_published_marks` & `original_published_status`, and sets `assessment_status = 'PUBLISHED'`.
