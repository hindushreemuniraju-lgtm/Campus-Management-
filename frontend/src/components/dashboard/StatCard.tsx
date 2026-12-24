import { useEffect, useState } from 'react';
import type { LucideIcon } from 'lucide-react';
import { motion } from 'motion/react';

interface StatCardProps {
  label: string;
  value: number;
  subtitle?: string;
  icon: LucideIcon;
}

export function StatCard({ label, value, subtitle, icon: Icon }: StatCardProps) {
  const [display, setDisplay] = useState(value);

  useEffect(() => {
    if (value === 0) {
      setDisplay(0);
      return;
    }
    let frame = 0;
    const steps = 12;
    const id = window.setInterval(() => {
      frame += 1;
      setDisplay(Math.round((value * frame) / steps));
      if (frame >= steps) {
        window.clearInterval(id);
        setDisplay(value);
      }
    }, 18);
    return () => window.clearInterval(id);
  }, [value]);

  return (
    <motion.div
      initial={{ opacity: 0, y: 10 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.24 }}
      className="bento-card p-5 space-y-2"
    >
      <div className="flex items-center justify-between gap-2">
        <span className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
          {label}
        </span>
        <span
          className="inline-flex h-8 w-8 items-center justify-center rounded-xl"
          style={{ backgroundColor: 'var(--brand-soft)', color: 'var(--brand-primary)' }}
        >
          <Icon className="h-4 w-4" aria-hidden="true" />
        </span>
      </div>
      <div className="text-2xl sm:text-3xl font-bold tabular-nums" style={{ color: 'var(--text-primary)' }}>
        {display.toLocaleString()}
      </div>
      {subtitle && (
        <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>
          {subtitle}
        </p>
      )}
    </motion.div>
  );
}
