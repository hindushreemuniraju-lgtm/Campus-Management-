import { useEffect, useMemo, useState, type ReactNode } from 'react';
import {
  PALETTES,
  ThemeContext,
  type PaletteId,
  type ResolvedTheme,
  type ThemeContextValue,
  type ThemeMode,
} from './themeContextValue';

const THEME_STORAGE_KEY = 'smartcampus-theme';
const PALETTE_STORAGE_KEY = 'smartcampus-palette';

function getSystemTheme(): ResolvedTheme {
  if (typeof window === 'undefined' || !window.matchMedia) {
    return 'light';
  }
  return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

function readStoredTheme(): ThemeMode {
  try {
    const stored = localStorage.getItem(THEME_STORAGE_KEY);
    if (stored === 'light' || stored === 'dark' || stored === 'system') {
      return stored;
    }
  } catch {
    // Ignore storage errors in restricted contexts
  }
  return 'light';
}

function readStoredPalette(): PaletteId {
  try {
    const stored = localStorage.getItem(PALETTE_STORAGE_KEY);
    if (stored && PALETTES.some((p) => p.id === stored)) {
      return stored as PaletteId;
    }
  } catch {
    // Ignore storage errors
  }
  return 'deep-teal';
}

export function ThemeProvider({ children }: { children: ReactNode }) {
  const [theme, setThemeState] = useState<ThemeMode>(readStoredTheme);
  const [palette, setPaletteState] = useState<PaletteId>(readStoredPalette);
  const [systemTheme, setSystemTheme] = useState<ResolvedTheme>(getSystemTheme);

  useEffect(() => {
    if (typeof window === 'undefined' || !window.matchMedia) return;
    const media = window.matchMedia('(prefers-color-scheme: dark)');
    const listener = (event: MediaQueryListEvent) => {
      setSystemTheme(event.matches ? 'dark' : 'light');
    };
    media.addEventListener('change', listener);
    return () => media.removeEventListener('change', listener);
  }, []);

  const resolvedTheme: ResolvedTheme = theme === 'system' ? systemTheme : theme;

  useEffect(() => {
    const root = document.documentElement;
    if (resolvedTheme === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
    root.setAttribute('data-palette', palette);

    try {
      localStorage.setItem(THEME_STORAGE_KEY, theme);
      localStorage.setItem(PALETTE_STORAGE_KEY, palette);
    } catch {
      // Ignore storage errors
    }
  }, [theme, resolvedTheme, palette]);

  const value = useMemo<ThemeContextValue>(() => ({
    theme,
    resolvedTheme,
    palette,
    setTheme: setThemeState,
    setPalette: setPaletteState,
    cycleTheme: () => {
      setThemeState((prev) => {
        if (prev === 'light') return 'dark';
        if (prev === 'dark') return 'system';
        return 'light';
      });
    },
  }), [theme, resolvedTheme, palette]);

  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>;
}
