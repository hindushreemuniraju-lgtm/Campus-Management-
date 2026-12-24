import { Monitor, Moon, Sun } from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { useTheme, type ThemeMode } from '../../context/themeContextValue';

const MODES: { id: ThemeMode; label: string; icon: typeof Sun }[] = [
  { id: 'light', label: 'Light', icon: Sun },
  { id: 'dark', label: 'Dark', icon: Moon },
  { id: 'system', label: 'System', icon: Monitor },
];

export function ThemeSwitcher() {
  const { theme, setTheme } = useTheme();

  return (
    <div
      role="group"
      aria-label="Color theme"
      className="inline-flex items-center rounded-full p-1 border"
      style={{
        backgroundColor: 'var(--bg-elevated)',
        borderColor: 'var(--border-subtle)',
      }}
    >
      {MODES.map(({ id, label, icon: Icon }) => {
        const active = theme === id;
        return (
          <button
            key={id}
            type="button"
            onClick={() => setTheme(id)}
            aria-pressed={active}
            aria-label={`${label} theme`}
            title={`${label} theme`}
            className="relative flex items-center gap-1.5 rounded-full px-2.5 py-1.5 text-xs font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2"
            style={{
              color: active ? 'var(--text-primary)' : 'var(--text-secondary)',
              outlineColor: 'var(--brand-primary)',
            }}
          >
            {active && (
              <motion.span
                layoutId="theme-pill-indicator"
                transition={{ type: 'spring', stiffness: 420, damping: 32 }}
                className="absolute inset-0 rounded-full shadow-xs"
                style={{
                  backgroundColor: 'var(--bg-card)',
                  border: '1px solid var(--border-subtle)',
                }}
              />
            )}
            <span className="relative z-10 flex items-center gap-1">
              <AnimatePresence mode="wait" initial={false}>
                <motion.span
                  key={`${id}-${active}`}
                  initial={{ rotate: -20, scale: 0.85 }}
                  animate={{ rotate: 0, scale: 1 }}
                  exit={{ rotate: 20, scale: 0.85 }}
                  transition={{ duration: 0.18 }}
                  className="inline-flex"
                >
                  <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                </motion.span>
              </AnimatePresence>
              <span className="hidden sm:inline">{label}</span>
            </span>
          </button>
        );
      })}
    </div>
  );
}
