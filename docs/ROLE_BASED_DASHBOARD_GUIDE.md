# SmartCampus — Role-Based Dashboard Guide

## Administrator Portal (`/admin/*`)

- **Dashboard (`/admin/dashboard`):** Live counts for students, active students, teachers, active departments, subjects, pending activations, active accounts, and 7-day registrations; interactive Recharts distributions by department, semester, and account status.
- **Academic Structure (`/admin/academics`):** Tabbed management of Departments, Academic Years, Semesters, Sections, and Subjects.
- **Student Directory (`/admin/students`):** Searchable, filterable, paginated student directory with individual registration and detail/status view.
- **Teacher Directory (`/admin/teachers`):** Searchable, paginated teacher directory with registration form, activation token issuance, and status management.
- **Faculty Assignments (`/admin/assignments`):** Assign active teachers to active subjects and sections, and deactivate ended assignments.
- **Bulk Import (`/admin/import`) & Accounts (`/admin/accounts`):** Preserved Phase 4 CSV/Excel import and account lifecycle/audit workflows.

## Teacher Portal (`/teacher/*`)

- **Dashboard (`/teacher/dashboard`):** Faculty identity, department, designation, assigned subjects/sections/distinct students counters, and active assignments.
- **Assigned Subjects (`/teacher/assignments`):** Detailed view of assigned subjects and sections.
- **My Students (`/teacher/students`):** Paginated, searchable list of students enrolled in the teacher's active sections only.
- **Profile (`/teacher/profile`):** Verified faculty profile details.

## Student Portal (`/student/*`)

- **Dashboard (`/student/dashboard`):** USN, status, active department/semester/section enrollment, registered subjects, and assigned lecturers.
- **My Subjects (`/student/subjects`):** Active section subjects with credits, subject type, and lecturer contact details.
- **Profile (`/student/profile`):** Personal profile and full historical + active enrollment timeline.
