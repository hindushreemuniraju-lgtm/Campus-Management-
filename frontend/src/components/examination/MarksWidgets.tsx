import { useState } from 'react';
import { CheckCircle2, Lock, X, XCircle } from 'lucide-react';
import { motion } from 'motion/react';
import type {
  AssessmentStatus,
  AssessmentValidationResultDto,
  MarkResultStatus,
} from '../../types/examination';

export function AssessmentStatusBadge({ status }: { status: AssessmentStatus }) {
  const color =
    status === 'PUBLISHED'
      ? 'var(--status-success)'
      : status === 'DRAFT'
        ? 'var(--status-warning)'
        : 'var(--text-secondary)';
  return (
    <span
      className="inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold"
      style={{ borderColor: color, color }}
    >
      {status === 'PUBLISHED' && <CheckCircle2 className="h-3 w-3" />}
      {status === 'ARCHIVED' && <Lock className="h-3 w-3" />}
      {status}
    </span>
  );
}

export function AssessmentResultStatusBadge({ status }: { status: MarkResultStatus }) {
  const color =
    status === 'SCORED'
      ? 'var(--status-success)'
      : status === 'ABSENT'
        ? 'var(--status-error)'
        : 'var(--text-secondary)';
  return (
    <span
      className="inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-[11px] font-semibold"
      style={{ borderColor: color, color }}
    >
      {status === 'SCORED' && <CheckCircle2 className="h-3 w-3" />}
      {status === 'ABSENT' && <XCircle className="h-3 w-3" />}
      {status}
    </span>
  );
}

export function PublishMarksDialog({
  open,
  title,
  validation,
  submitting,
  onCancel,
  onConfirm,
}: {
  open: boolean;
  title: string;
  validation: AssessmentValidationResultDto | null;
  submitting: boolean;
  onCancel: () => void;
  onConfirm: () => void;
}) {
  if (!open || !validation) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      aria-labelledby="publish-marks-title"
    >
      <motion.div
        initial={{ opacity: 0, scale: 0.96 }}
        animate={{ opacity: 1, scale: 1 }}
        transition={{ duration: 0.18 }}
        className="bento-card w-full max-w-md p-6 space-y-4"
      >
        <div className="flex items-center justify-between">
          <h3 id="publish-marks-title" className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
            Publish Assessment Results
          </h3>
          <button type="button" onClick={onCancel} aria-label="Close publish dialog" className="p-1">
            <X className="h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
          </button>
        </div>

        <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
          Publishing <strong>{title}</strong> will make results visible to students and lock the original published snapshot.
        </p>

        <div className="grid grid-cols-3 gap-2 text-center text-xs">
          <div className="rounded-xl border p-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
            <div className="font-bold text-sm" style={{ color: 'var(--status-success)' }}>{validation.scoredCount}</div>
            <div style={{ color: 'var(--text-secondary)' }}>Scored</div>
          </div>
          <div className="rounded-xl border p-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
            <div className="font-bold text-sm" style={{ color: 'var(--status-error)' }}>{validation.absentCount}</div>
            <div style={{ color: 'var(--text-secondary)' }}>Absent</div>
          </div>
          <div className="rounded-xl border p-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
            <div className="font-bold text-sm" style={{ color: 'var(--status-warning)' }}>{validation.unmarkedCount}</div>
            <div style={{ color: 'var(--text-secondary)' }}>Unmarked</div>
          </div>
        </div>

        {validation.blockingErrors.length > 0 && (
          <div role="alert" className="rounded-xl border p-3 text-xs space-y-1" style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}>
            {validation.blockingErrors.map((err) => (
              <p key={err}>{err}</p>
            ))}
          </div>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onCancel}
            className="rounded-xl border px-3.5 py-2 text-xs font-semibold"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={!validation.readyToPublish || submitting}
            onClick={onConfirm}
            className="rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
            style={{ backgroundColor: 'var(--brand-primary)' }}
          >
            {submitting ? 'Publishing...' : 'Confirm & Publish'}
          </button>
        </div>
      </motion.div>
    </div>
  );
}

export function MarksAmendmentDialog({
  open,
  usn,
  maxMarks,
  submitting,
  onCancel,
  onSubmit,
}: {
  open: boolean;
  usn: string;
  maxMarks: number;
  submitting: boolean;
  onCancel: () => void;
  onSubmit: (payload: { newStatus: 'SCORED' | 'ABSENT'; newMarks: number | null; reason: string }) => void;
}) {
  const [newStatus, setNewStatus] = useState<'SCORED' | 'ABSENT'>('SCORED');
  const [marks, setMarks] = useState('');
  const [reason, setReason] = useState('');

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      aria-labelledby="amend-mark-title"
    >
      <div className="bento-card w-full max-w-md p-6 space-y-4">
        <div className="flex items-center justify-between">
          <h3 id="amend-mark-title" className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
            Amend Published Mark ({usn})
          </h3>
          <button type="button" onClick={onCancel} aria-label="Close amendment dialog">
            <X className="h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
          </button>
        </div>

        <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
          Published marks remain read-only unless an institutional marks amendment policy is enabled. Any permitted amendment is permanently audited.
        </p>

        <div className="space-y-3 text-xs">
          <label className="block space-y-1">
            <span style={{ color: 'var(--text-secondary)' }}>New Status</span>
            <select
              value={newStatus}
              onChange={(e) => setNewStatus(e.target.value as 'SCORED' | 'ABSENT')}
              className="w-full rounded-xl border px-3 py-2 text-sm"
              style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <option value="SCORED">SCORED</option>
              <option value="ABSENT">ABSENT</option>
            </select>
          </label>

          {newStatus === 'SCORED' && (
            <label className="block space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>New Marks (0 – {maxMarks})</span>
              <input
                type="number"
                step="0.01"
                min="0"
                max={maxMarks}
                value={marks}
                onChange={(e) => setMarks(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              />
            </label>
          )}

          <label className="block space-y-1">
            <span style={{ color: 'var(--text-secondary)' }}>Mandatory Amendment Reason</span>
            <textarea
              rows={3}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Explain the verified reason for this marks amendment..."
              className="w-full rounded-xl border px-3 py-2 text-sm"
              style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
          </label>
        </div>

        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={onCancel}
            className="rounded-xl border px-3.5 py-2 text-xs font-semibold"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={submitting || reason.trim().length < 5 || (newStatus === 'SCORED' && marks === '')}
            onClick={() =>
              onSubmit({
                newStatus,
                newMarks: newStatus === 'SCORED' ? Number(marks) : null,
                reason: reason.trim(),
              })
            }
            className="rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
            style={{ backgroundColor: 'var(--brand-primary)' }}
          >
            {submitting ? 'Submitting...' : 'Submit Amendment'}
          </button>
        </div>
      </div>
    </div>
  );
}
