import { CheckCircle2, ClipboardCheck, X, XCircle } from 'lucide-react';
import { motion } from 'motion/react';
import type { AttendanceStatus } from '../../types/attendance';

export function AttendanceProgressRing({
  percentage,
  label = 'Overall',
  bandColor,
}: {
  percentage: number;
  label?: string;
  bandColor?: string;
}) {
  const radius = 38;
  const circumference = 2 * Math.PI * radius;
  const clamped = Math.max(0, Math.min(100, percentage));
  const offset = circumference - (clamped / 100) * circumference;
  const strokeColor =
    bandColor ??
    (clamped >= 90
      ? 'var(--status-success)'
      : clamped >= 85
        ? 'var(--status-warning)'
        : 'var(--status-error)');

  return (
    <div className="inline-flex items-center gap-4">
      <svg width="96" height="96" viewBox="0 0 96 96" role="img" aria-label={`${label} attendance ${clamped}%`}>
        <circle
          cx="48"
          cy="48"
          r={radius}
          fill="none"
          stroke="var(--border-subtle)"
          strokeWidth="8"
        />
        <circle
          cx="48"
          cy="48"
          r={radius}
          fill="none"
          stroke={strokeColor}
          strokeWidth="8"
          strokeLinecap="round"
          strokeDasharray={circumference}
          strokeDashoffset={offset}
          transform="rotate(-90 48 48)"
        />
        <text
          x="48"
          y="52"
          textAnchor="middle"
          fontSize="16"
          fontWeight="700"
          fill="var(--text-primary)"
        >
          {clamped.toFixed(0)}%
        </text>
      </svg>
    </div>
  );
}

export function AttendanceStatusToggle({
  studentName,
  value,
  disabled,
  onChange,
}: {
  studentName: string;
  value: AttendanceStatus | null;
  disabled: boolean;
  onChange: (next: AttendanceStatus) => void;
}) {
  return (
    <div className="inline-flex items-center gap-1.5" role="group" aria-label={`Attendance for ${studentName}`}>
      <button
        type="button"
        disabled={disabled}
        onClick={() => onChange('PRESENT')}
        aria-pressed={value === 'PRESENT'}
        className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-semibold transition-colors disabled:opacity-50"
        style={{
          backgroundColor: value === 'PRESENT' ? 'var(--status-success)' : 'var(--bg-main)',
          borderColor: value === 'PRESENT' ? 'var(--status-success)' : 'var(--border-subtle)',
          color: value === 'PRESENT' ? '#FFFFFF' : 'var(--text-primary)',
        }}
      >
        <CheckCircle2 className="h-3.5 w-3.5" /> Present
      </button>
      <button
        type="button"
        disabled={disabled}
        onClick={() => onChange('ABSENT')}
        aria-pressed={value === 'ABSENT'}
        className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-semibold transition-colors disabled:opacity-50"
        style={{
          backgroundColor: value === 'ABSENT' ? 'var(--status-error)' : 'var(--bg-main)',
          borderColor: value === 'ABSENT' ? 'var(--status-error)' : 'var(--border-subtle)',
          color: value === 'ABSENT' ? '#FFFFFF' : 'var(--text-primary)',
        }}
      >
        <XCircle className="h-3.5 w-3.5" /> Absent
      </button>
    </div>
  );
}

export function AttendanceReviewDialog({
  open,
  total,
  present,
  absent,
  unmarked,
  submitting,
  onCancel,
  onConfirm,
}: {
  open: boolean;
  total: number;
  present: number;
  absent: number;
  unmarked: number;
  submitting: boolean;
  onCancel: () => void;
  onConfirm: () => void;
}) {
  if (!open) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Review and submit attendance"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4 backdrop-blur-sm"
    >
      <motion.div
        initial={{ opacity: 0, scale: 0.96 }}
        animate={{ opacity: 1, scale: 1 }}
        className="bento-card w-full max-w-md p-6 space-y-4"
      >
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2">
            <ClipboardCheck className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h3 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
              Confirm Attendance Submission
            </h3>
          </div>
          <button type="button" onClick={onCancel} aria-label="Close review dialog">
            <X className="h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
          </button>
        </div>

        <div className="grid grid-cols-3 gap-2 text-center text-xs">
          <div className="rounded-xl border p-3" style={{ borderColor: 'var(--border-subtle)' }}>
            <div className="font-bold text-base" style={{ color: 'var(--text-primary)' }}>{total}</div>
            <div style={{ color: 'var(--text-secondary)' }}>Total</div>
          </div>
          <div className="rounded-xl border p-3" style={{ borderColor: 'var(--status-success)' }}>
            <div className="font-bold text-base" style={{ color: 'var(--status-success)' }}>{present}</div>
            <div style={{ color: 'var(--text-secondary)' }}>Present</div>
          </div>
          <div className="rounded-xl border p-3" style={{ borderColor: 'var(--status-error)' }}>
            <div className="font-bold text-base" style={{ color: 'var(--status-error)' }}>{absent}</div>
            <div style={{ color: 'var(--text-secondary)' }}>Absent</div>
          </div>
        </div>

        {unmarked > 0 ? (
          <p role="alert" className="text-xs font-semibold" style={{ color: 'var(--status-error)' }}>
            {unmarked} student(s) remain unmarked. Mark every student Present or Absent before submitting.
          </p>
        ) : (
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            Once submitted, this register becomes read-only and records the immutable original submission timestamp.
          </p>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onCancel}
            className="rounded-xl border px-3.5 py-2 text-xs font-medium"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={unmarked > 0 || submitting}
            onClick={onConfirm}
            className="rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
            style={{ backgroundColor: 'var(--brand-primary)' }}
          >
            {submitting ? 'Submitting...' : 'Confirm & Submit'}
          </button>
        </div>
      </motion.div>
    </div>
  );
}

export function AttendanceEmptyState({ title, description }: { title: string; description: string }) {
  return (
    <div className="bento-card p-8 text-center space-y-1.5">
      <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>{title}</h3>
      <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>{description}</p>
    </div>
  );
}
