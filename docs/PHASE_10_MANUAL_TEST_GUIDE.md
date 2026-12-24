# Phase 10 Manual Browser Verification Guide (Fictional Data Only)

1. Login as `ADMIN01`/`ADMIN02` -> `/admin/notifications`: create a draft announcement, publish it to `ALL_USERS`, and verify outbox delivery counts update.
2. Verify the notification bell unread badge in the top bar increments, click it to open `/notifications`, filter by category, mark one read, and test Preferences.
3. Login as a lecturer -> submit attendance with an `ABSENT` student, then verify the student's `/notifications` shows `Absence Recorded` (and `WHATSAPP` mock outbox entry appears redacted in `/admin/notifications`).
4. Verify all 7 UI palettes, Light/Dark/System modes, and mobile bottom navigation.
