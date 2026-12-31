# SmartCampus — End-to-End Browser Testing Guide (Phase 11)

## 1. Current Local Status
- `playwright` and Chromium binaries are **not installed** in `frontend/node_modules` (`npx --no-install playwright --version` exited with missing package).
- `chrome_devtools` MCP is unavailable in this environment.
- Therefore, automated real-browser E2E execution is **BLOCKED / PENDING** until Playwright is installed locally.

## 2. How to Run Playwright Locally
1. Install Playwright in `c:\CAMPUS MANAGEMENT\frontend`:
   ```powershell
   npm install -D @playwright/test
   npx playwright install chromium
   ```
2. Start PostgreSQL, Spring Boot (`8080`), and Vite (`5173`).
3. Create isolated browser contexts (`browser.newContext()`) for `ADMIN`, `TEACHER`, and `STUDENT` using synthetic test accounts (never commit real passwords) and run `npx playwright test`.
