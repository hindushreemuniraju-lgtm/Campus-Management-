# Phase 9 Manual Browser Verification Guide (Fictional Data Only)

1. Login as `ADMIN01`/`ADMIN02` -> `/admin/assessment-policies`: create & activate an illustrative policy.
2. Login as an active lecturer -> `/teacher/marks/create`: create a draft assessment for an assigned subject/section.
3. Open gradebook (`/teacher/marks/assessment/:id`), enter marks (`0` and max), mark one `ABSENT`, attempt invalid marks (`-1` or `> max`), save draft.
4. Login as an enrolled student -> `/student/marks`: verify draft marks are hidden.
5. As lecturer -> `/teacher/marks/assessment/:id/upload`: download CSV template, upload, preview, confirm draft, then click **Review & Publish**.
6. Login as student -> `/student/marks`: verify published marks & subject summary; verify `/admin/marks` is forbidden (`403`).
7. Login as admin -> `/admin/marks`: verify reports, CSV/Excel exports, and read-only amendment audit; test all 7 palettes and mobile layout.
