# Phase 5 Manual Test Guide

## Prerequisites
- PostgreSQL running (`smartcampus-postgres` healthy on port `5432`)
- Backend running on `http://localhost:8080`
- Frontend running on `http://localhost:5173`
- Existing `ADMIN01` account (`ACTIVE`)

## Suggested Manual Walkthrough

1. **Administrator Workflow (`/login` -> `/admin/dashboard`):**
   - Sign in as `ADMIN01`.
   - Verify live PostgreSQL counts and charts on `/admin/dashboard`.
   - Open `/admin/academics` and verify Departments, Academic Years, Semesters, Sections, and Subjects.
   - Open `/admin/teachers`, register a test lecturer (e.g. `FAC501`), and copy the dev activation token.
   - Open `/admin/assignments` and assign `FAC501` to a subject and section.
   - Open `/admin/students`, register a test student in that same section, and copy the dev activation token.
2. **Teacher Workflow (`/activate` -> `/login` -> `/teacher/dashboard`):**
   - Activate `FAC501`, sign in, and verify `/teacher/dashboard`, `/teacher/assignments`, `/teacher/students`, and `/teacher/profile`.
3. **Student Workflow (`/activate` -> `/login` -> `/student/dashboard`):**
   - Activate the student USN, sign in, and verify `/student/dashboard`, `/student/subjects`, and `/student/profile`.
4. **Theme & Responsiveness:**
   - Test all 7 palettes (with `Deep Teal & Porcelain` as default), Light/Dark/System modes, desktop collapsible sidebar, and mobile drawer.
