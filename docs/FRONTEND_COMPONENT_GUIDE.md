# SmartCampus — Frontend Component Guide (Phase 5)

## Shared Authenticated Shell

- [`AuthenticatedShell.tsx`](file:///c:/CAMPUS%20MANAGEMENT/frontend/src/components/layout/AuthenticatedShell.tsx): Collapsible desktop sidebar, mobile slide-out drawer, top bar with `AppearancePanel`, `ThemeSwitcher`, notifications placeholder button, Change Password link, and Sign Out button.
- [`roleNavItems.ts`](file:///c:/CAMPUS%20MANAGEMENT/frontend/src/components/layout/roleNavItems.ts): Centralized navigation definitions for `ADMIN_NAV_ITEMS`, `TEACHER_NAV_ITEMS`, and `STUDENT_NAV_ITEMS`.
- [`StatCard.tsx`](file:///c:/CAMPUS%20MANAGEMENT/frontend/src/components/dashboard/StatCard.tsx): Animated numeric counter Bento card (`18ms × 12 steps`) respecting CSS design tokens.
- [`PaginationBar.tsx`](file:///c:/CAMPUS%20MANAGEMENT/frontend/src/components/common/PaginationBar.tsx): Accessible Previous/Next pagination controls.

## Theme & Palette Preservation

All Phase 5 components exclusively use CSS variables (`--bg-main`, `--bg-card`, `--text-primary`, `--text-secondary`, `--border-subtle`, `--brand-primary`, `--status-success`, `--status-error`, `--status-warning`), preserving all 7 approved palettes (`Deep Teal & Porcelain` default) and Light/Dark/System modes.
