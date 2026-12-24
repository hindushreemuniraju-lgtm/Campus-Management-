import { motion } from 'motion/react';
import { logoEntranceVariant } from '../../animations/variants';

interface SmartCampusLogoProps {
  size?: number;
  showText?: boolean;
}

export function SmartCampusLogo({ size = 36, showText = true }: SmartCampusLogoProps) {
  return (
    <motion.div
      variants={logoEntranceVariant}
      initial="hidden"
      animate="visible"
      className="inline-flex items-center gap-2.5 select-none"
    >
      <div
        className="flex items-center justify-center rounded-xl text-white shadow-sm"
        style={{
          width: size,
          height: size,
          background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))',
        }}
        aria-hidden="true"
      >
        <svg
          width={Math.round(size * 0.58)}
          height={Math.round(size * 0.58)}
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M22 10v6M2 10l10-5 10 5-10 5z" />
          <path d="M6 12v5c0 1.66 2.69 3 6 3s6-1.34 6-3v-5" />
          <circle cx="22" cy="17" r="1" fill="currentColor" />
        </svg>
      </div>
      {showText && (
        <div className="flex flex-col leading-none">
          <span
            className="text-base font-bold tracking-tight"
            style={{ color: 'var(--text-primary)' }}
          >
            SmartCampus
          </span>
          <span
            className="text-[11px] font-medium"
            style={{ color: 'var(--text-secondary)' }}
          >
            Your Campus. Connected.
          </span>
        </div>
      )}
    </motion.div>
  );
}
