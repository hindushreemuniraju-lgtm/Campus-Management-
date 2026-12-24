import { Link } from 'react-router-dom';
import { ArrowLeft, KeyRound, ShieldAlert } from 'lucide-react';
import { motion } from 'motion/react';
import { fadeUpVariant } from '../../animations/variants';

export function AuthPlaceholderPage() {
  return (
    <div className="mx-auto max-w-2xl px-4 py-16 sm:px-6">
      <motion.div
        variants={fadeUpVariant}
        initial="hidden"
        animate="visible"
        className="bento-card p-8 space-y-6"
      >
        <div
          className="inline-flex items-center gap-2 rounded-full px-3 py-1 text-xs font-semibold"
          style={{
            backgroundColor: 'var(--status-warning-soft)',
            color: 'var(--status-warning)',
          }}
        >
          <ShieldAlert className="h-4 w-4" aria-hidden="true" />
          Not Yet Implemented — Scheduled for Phase 4
        </div>

        <div className="space-y-2">
          <h1 className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
            Authentication &amp; USN Sign-In
          </h1>
          <p className="text-sm leading-relaxed" style={{ color: 'var(--text-secondary)' }}>
            Real authentication is intentionally excluded from Phase 1. In Phase 4, SmartCampus
            will implement USN-based student login, Faculty ID login, BCrypt password hashing,
            rate limiting, and mandatory first-login password changes.
          </p>
        </div>

        <div
          className="rounded-2xl p-4 border space-y-2 text-sm"
          style={{
            backgroundColor: 'var(--bg-elevated)',
            borderColor: 'var(--border-subtle)',
          }}
        >
          <div className="flex items-center gap-2 font-semibold" style={{ color: 'var(--text-primary)' }}>
            <KeyRound className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
            Planned Security Controls
          </div>
          <ul className="list-disc pl-5 space-y-1 text-xs" style={{ color: 'var(--text-secondary)' }}>
            <li>Additional identity verification before temporary credential activation</li>
            <li>Mandatory password rotation on first login</li>
            <li>Generic authentication error messages &amp; brute-force protection</li>
          </ul>
        </div>

        <div className="flex flex-wrap gap-3">
          <Link
            to="/"
            className="inline-flex items-center gap-2 rounded-full px-5 py-2.5 text-sm font-semibold border"
            style={{
              backgroundColor: 'var(--bg-elevated)',
              borderColor: 'var(--border-subtle)',
              color: 'var(--text-primary)',
            }}
          >
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Back to Landing Page
          </Link>
          <Link
            to="/preview/student"
            className="inline-flex items-center gap-2 rounded-full px-5 py-2.5 text-sm font-semibold text-white"
            style={{
              background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))',
            }}
          >
            View Student UI Preview
          </Link>
        </div>
      </motion.div>
    </div>
  );
}
