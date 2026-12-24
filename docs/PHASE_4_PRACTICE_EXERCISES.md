# SmartCampus — Phase 4 Practice Exercises

1. **SecureRandom Tokens:** Modify `AuthSecurityAndImportLab.java` to print token entropy bits and verify two generated tokens never collide.
2. **CSV Edge Case:** Add a test in `AuthAndImportIntegrationTest` with a quoted comma in `parent_name` (e.g., `"Kumar, Suresh"`).
3. **Rate Limiter:** Write a unit test for `LoginRateLimiter` verifying `maxAttempts + 1` returns `false` and `reset(key)` restores access.
