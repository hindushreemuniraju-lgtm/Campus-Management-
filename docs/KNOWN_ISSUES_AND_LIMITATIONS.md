# SmartCampus — Known Issues & Limitations (Phase 11)

1. **Automated Real-Browser E2E (`Playwright` / `chrome_devtools`):** `playwright` and Chromium are not installed locally, and `chrome_devtools` MCP is unavailable. Multi-role browser verification remains pending manual sign-in or local Playwright installation.
2. **OCR Character Substitution (`0` vs `O`):** Native Tesseract `5.4.0` (`eng.traineddata`) occasionally reads `FAC01` as `FACO1` on synthetic images. `TimetableDatabaseMatcher` intentionally flags these as `MISSING_REQUIRED` rather than silently assigning the wrong lecturer; admins resolve them in the review grid and can save reusable aliases.
3. **Full-Page Multi-Row WEBP Encoding in Tests:** TwelveMonkeys `imageio-webp` is a reader-only ImageIO plugin; `cwebp`, `magick`, and `ffmpeg` are not installed on this host, so automated WEBP testing used a minimal `1x1` VP8L fixture.
4. **2,000-User Staging Load Test:** Local benchmarks verified `10`/`25`/`50` concurrent read/CSRF tiers (`0%` error); full 2,000-user authenticated write-mix staging load testing belongs to Phase 12.
5. **External Notification Delivery:** Email (SMTP), WhatsApp Cloud API, and mobile push remain disabled (`enabled=false`, local mock mode).
