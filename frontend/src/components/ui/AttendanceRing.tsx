import { motion } from 'motion/react';

interface AttendanceRingProps {
  percentage: number;
  size?: number;
  strokeWidth?: number;
  label: string;
}

export function AttendanceRing({
  percentage,
  size = 88,
  strokeWidth = 8,
  label,
}: AttendanceRingProps) {
  const radius = (size - strokeWidth) / 2;
  const circumference = 2 * Math.PI * radius;
  const clamped = Math.max(0, Math.min(100, percentage));
  const offset = circumference - (clamped / 100) * circumference;

  const strokeColor =
    clamped >= 90
      ? 'var(--status-success)'
      : clamped >= 85
        ? 'var(--status-warning)'
        : 'var(--status-error)';

  return (
    <div className="inline-flex flex-col items-center gap-1.5">
      <div className="relative inline-flex items-center justify-center" style={{ width: size, height: size }}>
        <svg width={size} height={size} className="-rotate-90">
          <circle
            cx={size / 2}
            cy={size / 2}
            r={radius}
            fill="none"
            stroke="var(--border-subtle)"
            strokeWidth={strokeWidth}
          />
          <motion.circle
            cx={size / 2}
            cy={size / 2}
            r={radius}
            fill="none"
            stroke={strokeColor}
            strokeWidth={strokeWidth}
            strokeLinecap="round"
            strokeDasharray={circumference}
            initial={{ strokeDashoffset: circumference }}
            animate={{ strokeDashoffset: offset }}
            transition={{ duration: 0.9, ease: [0.22, 1, 0.36, 1] }}
          />
        </svg>
        <span
          className="absolute text-base font-bold tabular-nums"
          style={{ color: 'var(--text-primary)' }}
        >
          {clamped}%
        </span>
      </div>
      <span className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
        {label}
      </span>
    </div>
  );
}
