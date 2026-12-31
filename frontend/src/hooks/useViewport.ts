import { useEffect, useState } from 'react';

export type ViewportKind = 'mobile' | 'tablet' | 'desktop';

export interface ViewportState {
  width: number;
  kind: ViewportKind;
  isMobile: boolean;
  isTablet: boolean;
  isDesktop: boolean;
}

function classifyWidth(width: number): ViewportKind {
  if (width < 768) return 'mobile';
  if (width < 1024) return 'tablet';
  return 'desktop';
}

function readWidth(): number {
  if (typeof window === 'undefined') return 1280;
  return window.innerWidth;
}

export function useViewport(): ViewportState {
  const [width, setWidth] = useState<number>(readWidth);

  useEffect(() => {
    const onResize = () => {
      setWidth(readWidth());
    };
    window.addEventListener('resize', onResize, { passive: true });
    return () => window.removeEventListener('resize', onResize);
  }, []);

  const kind = classifyWidth(width);
  return {
    width,
    kind,
    isMobile: kind === 'mobile',
    isTablet: kind === 'tablet',
    isDesktop: kind === 'desktop',
  };
}
