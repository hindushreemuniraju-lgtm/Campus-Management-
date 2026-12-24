# SmartCampus — Multi-Palette Theme System

- **Supported Palettes (All support Light, Dark, and System modes):**
  1. `deep-teal` — **Deep Teal & Porcelain (DEFAULT)**
  2. `arctic-glass` — **Arctic Glass**
  3. `sunset-glass` — **Sunset Glass**
  4. `obsidian-champagne` — **Obsidian & Champagne**
  5. `forest-bloom` — **Forest & Bloom**
  6. `ink-coral` — **Ink & Coral**
  7. `jet-cherry` — **Jet & Cherry**
- **Appearance Modes:** `light` (default when unset), `dark`, and `system` (follows `prefers-color-scheme`).
- **Persistence:** `localStorage` keys `smartcampus-palette` and `smartcampus-theme`.
- **Zero-Flash Startup:** Inline `<script>` in `frontend/index.html` sets `data-palette` and `.dark` on `<html>` before React hydrates.
- **Controls:** `AppearancePanel` (glassmorphism popover in `Navbar` and `PreviewDashboardShell`) and `ThemeSwitcher`.
