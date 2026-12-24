import { useEffect, useState } from 'react';
import { Check, Monitor, Moon, Palette, Sun, X } from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { PALETTES, useTheme, type ThemeMode } from '../../context/themeContextValue';

const APPEARANCE_MODES: { id: ThemeMode; label: string; icon: typeof Sun }[] = [
  { id: 'light', label: 'Light', icon: Sun },
  { id: 'dark', label: 'Dark', icon: Moon },
  { id: 'system', label: 'System', icon: Monitor },
];

export function AppearancePanel() {
  const [open, setOpen] = useState(false);
  const { theme, resolvedTheme, palette, setTheme, setPalette } = useTheme();

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setOpen(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open]);

  const activePaletteMeta = PALETTES.find((p) => p.id === palette) ?? PALETTES[0];

  return (
    <div className="relative">
      <button
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        aria-expanded={open}
        aria-label="Open appearance settings"
        title={`Appearance: ${activePaletteMeta.name}`}
        className="inline-flex items-center gap-1.5 rounded-full px-3 py-1.5 text-xs font-medium border transition-colors"
        style={{
          backgroundColor: 'var(--bg-elevated)',
          borderColor: 'var(--border-subtle)',
          color: 'var(--text-primary)',
        }}
      >
        <Palette className="h-3.5 w-3.5" style={{ color: 'var(--brand-primary)' }} aria-hidden="true" />
        <span className="hidden lg:inline">{activePaletteMeta.name}</span>
      </button>

      <AnimatePresence>
        {open && (
          <>
            <div
              className="fixed inset-0 z-40"
              onClick={() => setOpen(false)}
              aria-hidden="true"
            />
            <motion.div
              role="dialog"
              aria-label="Appearance settings"
              initial={{ opacity: 0, y: 8, scale: 0.97 }}
              animate={{ opacity: 1, y: 0, scale: 1 }}
              exit={{ opacity: 0, y: 8, scale: 0.97 }}
              transition={{ duration: 0.18, ease: [0.22, 1, 0.36, 1] }}
              className="fixed right-4 top-16 sm:absolute sm:right-0 sm:top-11 z-50 w-[min(22rem,calc(100vw-2rem))] rounded-2xl p-4 glass-surface shadow-2xl space-y-4"
            >
              <div className="flex items-center justify-between">
                <div>
                  <h2 className="text-sm font-bold" style={{ color: 'var(--text-primary)' }}>
                    Appearance Settings
                  </h2>
                  <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                    Saved automatically to your browser
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => setOpen(false)}
                  aria-label="Close appearance settings"
                  className="rounded-lg p-1"
                  style={{ color: 'var(--text-secondary)' }}
                >
                  <X className="h-4 w-4" />
                </button>
              </div>

              {/* Appearance Mode: Light / Dark / System */}
              <div className="space-y-1.5">
                <p
                  className="text-[11px] font-semibold uppercase tracking-wider"
                  style={{ color: 'var(--text-secondary)' }}
                >
                  Mode
                </p>
                <div
                  role="group"
                  aria-label="Appearance mode"
                  className="grid grid-cols-3 gap-1.5 rounded-xl p-1 border"
                  style={{
                    backgroundColor: 'var(--bg-elevated)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  {APPEARANCE_MODES.map(({ id, label, icon: Icon }) => {
                    const active = theme === id;
                    return (
                      <button
                        key={id}
                        type="button"
                        onClick={() => setTheme(id)}
                        aria-pressed={active}
                        className="flex items-center justify-center gap-1.5 rounded-lg py-1.5 text-xs font-semibold transition-colors"
                        style={{
                          backgroundColor: active ? 'var(--bg-card)' : 'transparent',
                          color: active ? 'var(--text-primary)' : 'var(--text-secondary)',
                          boxShadow: active ? 'var(--shadow-card)' : 'none',
                        }}
                      >
                        <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                        <span>{label}</span>
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* 7 Color Palettes */}
              <div className="space-y-1.5">
                <p
                  className="text-[11px] font-semibold uppercase tracking-wider"
                  style={{ color: 'var(--text-secondary)' }}
                >
                  Color Palette (7 Themes)
                </p>
                <div className="space-y-1.5 max-h-72 overflow-y-auto pr-0.5">
                  {PALETTES.map((item) => {
                    const active = palette === item.id;
                    const swatches =
                      resolvedTheme === 'dark' ? item.darkSwatches : item.lightSwatches;
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => setPalette(item.id)}
                        aria-pressed={active}
                        className="w-full flex items-center justify-between gap-3 rounded-xl px-3 py-2 text-left border transition-colors"
                        style={{
                          backgroundColor: active ? 'var(--brand-soft)' : 'var(--bg-card)',
                          borderColor: active ? 'var(--brand-primary)' : 'var(--border-subtle)',
                        }}
                      >
                        <div className="flex items-center gap-2.5 min-w-0">
                          <div className="flex items-center -space-x-1 shrink-0" aria-hidden="true">
                            {swatches.map((hex, index) => (
                              <span
                                key={`${item.id}-${index}`}
                                className="h-4 w-4 rounded-full border border-black/10"
                                style={{ backgroundColor: hex }}
                              />
                            ))}
                          </div>
                          <div className="min-w-0">
                            <p
                              className="text-xs font-semibold truncate"
                              style={{ color: 'var(--text-primary)' }}
                            >
                              {item.name}
                            </p>
                            <p
                              className="text-[10px] truncate"
                              style={{ color: 'var(--text-secondary)' }}
                            >
                              {item.tagline}
                            </p>
                          </div>
                        </div>
                        {active && (
                          <Check
                            className="h-4 w-4 shrink-0"
                            style={{ color: 'var(--brand-primary)' }}
                            aria-hidden="true"
                          />
                        )}
                      </button>
                    );
                  })}
                </div>
              </div>
            </motion.div>
          </>
        )}
      </AnimatePresence>
    </div>
  );
}
