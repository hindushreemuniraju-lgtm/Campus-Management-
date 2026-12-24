import { useEffect, useState, type FormEvent } from 'react';
import { CheckCircle2, Clock, Lock, X, XCircle } from 'lucide-react';
import { motion } from 'motion/react';
import type { CorrectionRequestStatus } from '../../types/correction';

export function CorrectionStatusBadge({ status }: { status: CorrectionRequestStatus }) {
  const styles: Record<CorrectionRequestStatus, { color: string; icon: typeof Clock }> = {
    PENDING: { color: 'var(--status-warning)', icon: Clock },
    APPROVED: { color: 'var(--status-success)', icon: CheckCircle2 },
    REJECTED: { color: 'var(--status-error)', icon: XCircle },
    EXPIRED: { color: 'var(--text-secondary)', icon: Lock },
  };
  const cfg = styles[status];
  const Icon = cfg.icon;
  return (
    <span
      className="inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold"
      style={{ borderColor: cfg.color, color: cfg.color }}
    >
      <Icon className="h-3 w-3" />
      {status}
    </span>
  );
}

export function AttendanceCorrectionCountdown({
  correctionDeadlineAt,
  serverNow,
  locked,
  onExpired,
}: {
  correctionDeadlineAt: string;
  serverNow: string;
  locked: boolean;
  onExpired?: () => void;
}) {
  const [remainingMs, setRemainingMs] = useState<number>(() => {
    if (locked) return 0;
    const deadlineMs = Date.parse(correctionDeadlineAt);
    const serverMs = Date.parse(serverNow);
    return Math.max(0, deadlineMs - serverMs);
  });

  useEffect(() => {
    if (locked) {
      setRemainingMs(0);
      return;
    }
    const offset = Date.parse(serverNow) - Date.now();
    const deadlineMs = Date.parse(correctionDeadlineAt);

    const tick = () => {
      const syncedNow = Date.now() + offset;
      const next = Math.max(0, deadlineMs - syncedNow);
      setRemainingMs(next);
      if (next === 0 && onExpired) onExpired();
    };

    tick();
    const id = window.setInterval(tick, 30_000);
    return () => window.clearInterval(id);
  }, [correctionDeadlineAt, serverNow, locked, onExpired]);

  const deadlineIst = new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
  }).format(new Date(correctionDeadlineAt));

  if (locked || remainingMs <= 0) {
    return (
      <span
        className="inline-flex items-center gap-1 text-xs font-semibold"
        style={{ color: 'var(--status-error)' }}
      >
        <Lock className="h-3.5 w-3.5" /> Permanently Locked (Deadline: {deadlineIst} IST)
      </span>
    );
  }

  const totalMinutes = Math.floor(remainingMs / 60_000);
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;

  return (
    <span className="inline-flex items-center gap-1 text-xs font-medium" style={{ color: 'var(--status-warning)' }}>
      <Clock className="h-3.5 w-3.5" />
      {hours}h {minutes}m left · Deadline {deadlineIst} IST
    </span>
  );
}

export function CorrectionDecisionDialog({
  open,
  title,
  confirmLabel,
  submitting,
  onCancel,
  onConfirm,
}: {
  open: boolean;
  title: string;
  confirmLabel: string;
  submitting: boolean;
  onCancel: () => void;
  onConfirm: (reason: string) => void;
}) {
  const [reason, setReason] = useState('');

  if (!open) return null;

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!reason.trim()) return;
    onConfirm(reason.trim());
    setReason('');
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={title}
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4 backdrop-blur-sm"
    >
      <motion.div
        initial={{ opacity: 0, scale: 0.96 }}
        animate={{ opacity: 1, scale: 1 }}
        className="bento-card w-full max-w-md p-6 space-y-4"
      >
        <div className="flex items-start justify-between gap-2">
          <h3 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
            {title}
          </h3>
          <button type="button" onClick={onCancel} aria-label="Close dialog">
            <X className="h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="space-y-1">
            <label htmlFor="decision-reason" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
              Mandatory Decision Reason (max 500 chars)
            </label>
            <textarea
              id="decision-reason"
              required
              maxLength={500}
              rows={3}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Enter verified reason for this decision..."
              className="w-full rounded-xl border p-3 text-sm"
              style={{
                backgroundColor: 'var(--bg-main)',
                borderColor: 'var(--border-subtle)',
                color: 'var(--text-primary)',
              }}
            />
          </div>

          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={onCancel}
              className="rounded-xl border px-3.5 py-2 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting || !reason.trim()}
              className="rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              {submitting ? 'Processing...' : confirmLabel}
            </button>
          </div>
        </form>
      </motion.div>
    </div>
  );
}
