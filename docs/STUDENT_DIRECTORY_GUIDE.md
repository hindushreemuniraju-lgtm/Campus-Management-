# SmartCampus — Student Directory Guide

`AdminStudentController` (`/api/v1/admin/students`) provides paginated, server-filtered student management:

- **Search & Filters:** Case-insensitive search on `usn`, `firstName`, or `lastName`; optional `departmentCode`, `semester`, `section`, and `academicStatus` filters.
- **Data Minimization:** Directory rows return USN, name, active enrollment summary, academic status, and account activation status — never password hashes, token hashes, or sensitive guardian fields.
- **Individual Registration (`POST /api/v1/admin/students`):** Validates USN (`DefaultUsnValidationPolicy`), email, DOB (`< today`), and target section; creates `StudentEntity`, active `StudentEnrollmentEntity`, and a `PENDING_ACTIVATION` `UserEntity` with a single-use SHA-256-hashed activation token.
- **Detail & Lifecycle (`GET/PATCH /api/v1/admin/students/{id}`):** Displays enrollment history and permits updating permitted profile fields or `StudentStatus`.
