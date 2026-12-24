# SmartCampus — Animation Guidelines

- **Library:** Motion for React (`motion/react`) + GPU-composited CSS transitions (`transform` and `opacity` only).
- **Implemented Variants (`src/animations/variants.ts`):**
  - `logoEntranceVariant`: Subtle scale (`0.88 -> 1`) and fade on brand logo mount.
  - `staggerContainerVariant` & `fadeUpVariant`: Smooth staggered hero and Bento card entrances.
  - `cardHoverVariant`: Subtle `-4px` elevation and `1.01` scale on portal cards.
  - `floatCardVariant`: Gentle ambient float on the hero preview card.
  - `AttendanceRing`: Smooth SVG `stroke-dashoffset` progress animation.
  - `ThemeSwitcher`: Shared `layoutId="theme-pill-indicator"` spring pill transition.
- **Reduced Motion:** Wrapped in `<MotionConfig reducedMotion="user">` plus `@media (prefers-reduced-motion: reduce)` CSS fallback.
