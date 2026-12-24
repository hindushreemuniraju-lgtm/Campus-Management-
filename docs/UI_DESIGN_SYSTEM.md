# SmartCampus — UI Design System

- **Aesthetic:** Apple-inspired minimalism + Bento grid dashboard + selective glassmorphism (navbar, welcome banners, modals/overlays).
- **Typography:** Locally hosted `@fontsource/inter` with tabular numerals (`tabular-nums`) for percentages, marks, and countdowns.
- **Spacing & Radius:** 4px/8px spacing grid; `20px` (`rounded-[20px]`) Bento cards; generous whitespace; minimum `44px` touch targets on mobile.
- **Color Tokens (`src/styles/tokens.css`):**
  - Light (default): Main `#F5F7FB`, Card `#FFFFFF`, Brand `#4F46E5` / `#7C3AED`, Text `#0F172A` / `#64748B`, Border `#E2E8F0`, Success `#059669`, Error `#DC2626`, Warning `#D97706`, Info `#2563EB`.
  - Dark: Main `#0B1120`, Card `#111827`, Elevated `#1E293B`, Brand `#818CF8` / `#A78BFA`, Text `#F8FAFC` / `#94A3B8`, Border `#334155`, Success `#34D399`, Error `#F87171`, Warning `#FBBF24`, Info `#60A5FA`.
- **Accessibility:** Icons + text labels alongside status colors; visible keyboard focus rings; responsive verification at `360px`, `390px`, `768px`, `1024px`, and `1440px`.
