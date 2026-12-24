# SmartCampus — PostgreSQL 16 Guide

## 1. Identifiers & Data Types
- **UUID (`id`):** Immutable internal primary key, matching Phase 2 domain `UUID`s.
- **VARCHAR / TEXT:** Bounded codes (`department_code`, `usn`, `faculty_id`, `subject_code`) and names.
- **DATE vs TIME vs TIMESTAMP vs TIMESTAMPTZ:**
  - `DATE`: Calendar date without time/timezone (`date_of_birth`, `enrolled_on`) -> Java `LocalDate`.
  - `TIME`: Wall-clock time without date (`start_time`) -> Java `LocalTime`.
  - `TIMESTAMP`: Date+time *without* timezone (avoid for events).
  - `TIMESTAMPTZ`: UTC-normalized instant (`created_at`, `updated_at`) -> Java `Instant` (display in `Asia/Kolkata`).
- **SMALLINT / INTEGER:** Bounded counts (`credits`, `semester_number`).
- **BOOLEAN:** Status flags (`active`, `whatsapp_consent_given`).

## 2. HikariCP Connection Pooling
Configured in `application.yml` (`maximum-pool-size: 20`, `minimum-idle: 5`, `connection-timeout: 20000`). Opening a TCP + TLS + auth PostgreSQL connection per HTTP request is expensive; HikariCP reuses pooled connections and bounds DB load.
