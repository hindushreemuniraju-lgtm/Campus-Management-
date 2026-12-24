import { createContext, useContext } from 'react';

export type ThemeMode = 'light' | 'dark' | 'system';
export type ResolvedTheme = 'light' | 'dark';

export type PaletteId =
  | 'deep-teal'
  | 'arctic-glass'
  | 'sunset-glass'
  | 'obsidian-champagne'
  | 'forest-bloom'
  | 'ink-coral'
  | 'jet-cherry';

export interface PaletteMeta {
  id: PaletteId;
  name: string;
  tagline: string;
  lightSwatches: [string, string, string];
  darkSwatches: [string, string, string];
}

export const PALETTES: PaletteMeta[] = [
  {
    id: 'deep-teal',
    name: 'Deep Teal & Porcelain',
    tagline: 'Default institutional balance',
    lightSwatches: ['#F6F8F8', '#0F766E', '#14B8A6'],
    darkSwatches: ['#071314', '#2DD4BF', '#5EEAD4'],
  },
  {
    id: 'arctic-glass',
    name: 'Arctic Glass',
    tagline: 'Crisp sky & frosted clarity',
    lightSwatches: ['#F3F7FC', '#0284C7', '#38BDF8'],
    darkSwatches: ['#07101E', '#38BDF8', '#7DD3FC'],
  },
  {
    id: 'sunset-glass',
    name: 'Sunset Glass',
    tagline: 'Warm amber & terracotta',
    lightSwatches: ['#FDF7F4', '#EA580C', '#F59E0B'],
    darkSwatches: ['#180E0B', '#FB923C', '#FBBF24'],
  },
  {
    id: 'obsidian-champagne',
    name: 'Obsidian & Champagne',
    tagline: 'Refined slate & warm gold',
    lightSwatches: ['#F8F6F2', '#9A7B2C', '#C5A059'],
    darkSwatches: ['#0B0B0D', '#E5C98B', '#F3DFB1'],
  },
  {
    id: 'forest-bloom',
    name: 'Forest & Bloom',
    tagline: 'Botanical green & rose accent',
    lightSwatches: ['#F4F8F5', '#15803D', '#EC4899'],
    darkSwatches: ['#07140D', '#4ADE80', '#F472B6'],
  },
  {
    id: 'ink-coral',
    name: 'Ink & Coral',
    tagline: 'Deep indigo & vibrant coral',
    lightSwatches: ['#F6F6FA', '#1E1B4B', '#F43F5E'],
    darkSwatches: ['#090914', '#FB7185', '#818CF8'],
  },
  {
    id: 'jet-cherry',
    name: 'Jet & Cherry',
    tagline: 'High-contrast crimson & charcoal',
    lightSwatches: ['#F9F6F7', '#BE123C', '#E11D48'],
    darkSwatches: ['#0A090A', '#FB7185', '#F43F5E'],
  },
];

export interface ThemeContextValue {
  theme: ThemeMode;
  resolvedTheme: ResolvedTheme;
  palette: PaletteId;
  setTheme: (mode: ThemeMode) => void;
  setPalette: (palette: PaletteId) => void;
  cycleTheme: () => void;
}

export const ThemeContext = createContext<ThemeContextValue | undefined>(undefined);

export function useTheme(): ThemeContextValue {
  const ctx = useContext(ThemeContext);
  if (!ctx) {
    throw new Error('useTheme must be used within a ThemeProvider');
  }
  return ctx;
}
