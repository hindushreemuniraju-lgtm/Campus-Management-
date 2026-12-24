# SmartCampus — Spring Security Guide

- **`SecurityFilterChain` (`SecurityConfig.java`):** Enforces CSRF (`CookieCsrfTokenRepository.withHttpOnlyFalse()`), restricted CORS (`allowCredentials=true`), `SessionCreationPolicy.IF_REQUIRED`, session fixation migration, and JSON `401`/`403` responses.
- **`@EnableMethodSecurity` & `@PreAuthorize`:** Enforces role checks (`hasRole('ADMIN')`, `hasRole('TEACHER')`, `hasRole('STUDENT')`) at controller/service boundaries.
- **Object-Level Authorization:** `StudentProfileController` verifies `studentId.equals(principal.getStudentId())` unless the caller is `ADMIN`.
