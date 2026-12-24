# SmartCampus — Project Requirements

## 1. Identity & Scale
- **Name:** SmartCampus
- **Tagline:** Your Campus. Connected.
- **Target Users:** Students, Lecturers, Administrators, and Parents (via WhatsApp notifications).
- **Target Scale:** 2,000+ registered users (with concurrent-user capacity verified via Apache JMeter load testing in Phase 11).
- **Platforms:** Responsive web application across smartphones (`360px`–`390px`), tablets (`768px`), laptops (`1024px`), and desktops (`1440px+`).

## 2. Functional Scope (Phased Delivery)
- **Authentication & Onboarding:** USN-based student login, Faculty ID login, pre-created student accounts, temporary password generation (`FIRST3` + `DDMMYYYY`), mandatory first-login password change, bulk CSV/Excel student upload.
- **Academic Structure:** Departments, academic years, semesters, sections, subjects, classrooms, holidays.
- **Timetable Management:** Excel/CSV timetable upload, conflict detection (lecturer, classroom, section, duplicate periods, invalid time ranges), student & teacher schedules, session generation.
- **Attendance & 24-Hour Lock:** Session-linked attendance marking (`PRESENT` / `ABSENT`), configurable attendance percentage calculation, student correction requests, strict 24-hour `ABSENT -> PRESENT` correction window, permanent locking after 24 hours.
- **Internal Marks & Reports:** Subject-wise internal assessments, absence handling distinct from zero, publication toggle, audit history, performance reports.
- **Parent Notifications:** Meta WhatsApp Cloud API integration using transactional outbox, parent consent, absence & correction templates, lecturer contact details.
- **Campus Content & Governance:** Study materials, announcements, append-only audit logs, light/dark/system themes, Apple-inspired Bento UI with Motion animations.
