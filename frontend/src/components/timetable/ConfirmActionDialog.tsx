import { useEffect, useState } from 'react';
import { AlertTriangle, X } from 'lucide-react';

export interface ConfirmActionDialogProps {
  open: boolean;
  title: string;
  description: string;
  confirmLabel: string;
  cancelLabel?: string;
  variant?: 'danger' | 'warning' | 'primary';
  busy?: boolean;
  noteLabel?: string;
  notePlaceholder?: string;
  checkboxLabel?: string;
  defaultCheckboxChecked?: boolean;
  onConfirm: (options: { note: string; checked: boolean }) => void | Promise<void>;
  onCancel: () => void;
}

export function ConfirmActionDialog({
  open,
  title,
  description,
  confirmLabel,
  cancelLabel = 'Cancel',
  variant = 'danger',
  busy = false,
  noteLabel,
  notePlaceholder,
  checkboxLabel,
  defaultCheckboxChecked = true,
  onConfirm,
  onCancel,
}: ConfirmActionDialogProps) {
  const [note, setNote] = useState('');
  const [checked, setChecked] = useState(defaultCheckboxChecked);

  useEffect(() => {
    if (open) {
      setNote('');
      setChecked(defaultCheckboxChecked);
    }
  }, [open, defaultCheckboxChecked]);

  if (!open) return null;

  const confirmBg =
    variant === 'danger'
      ? 'var(--status-error)'
      : variant === 'warning'
        ? 'var(--status-warning)'
        : 'var(--brand-primary)';

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="confirm-action-dialog-title"
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/50 p-3 sm:p-4 backdrop-blur-sm"
    >
      <div
        className="bento-card w-full max-w-md p-5 sm:p-6 space-y-4 pb-[max(1.25rem,env(safe-area-inset-bottom))]"
        style={{ borderColor: variant === 'danger' ? 'var(--status-error)' : 'var(--border-subtle)' }}
      >
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-start gap-2.5">
            <AlertTriangle className="h-5 w-5 shrink-0 mt-0.5" style={{ color: confirmBg }} aria-hidden="true" />
            <div>
              <h3 id="confirm-action-dialog-title" className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
                {title}
              </h3>
              <p className="text-xs mt-1 leading-relaxed" style={{ color: 'var(--text-secondary)' }}>
                {description}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onCancel}
            disabled={busy}
            aria-label="Close confirmation dialog"
            className="rounded-lg p-1.5 min-h-[36px] min-w-[36px] flex items-center justify-center"
            style={{ color: 'var(--text-secondary)' }}
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {noteLabel && (
          <div className="space-y-1">
            <label htmlFor="confirm-dialog-note" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
              {noteLabel}
            </label>
            <input
              id="confirm-dialog-note"
              type="text"
              maxLength={255}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder={notePlaceholder}
              className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]"
              style={{
                backgroundColor: 'var(--bg-main)',
                borderColor: 'var(--border-subtle)',
                color: 'var(--text-primary)',
              }}
            />
          </div>
        )}

        {checkboxLabel && (
          <label className="flex items-center gap-2.5 text-xs cursor-pointer min-h-[40px]" style={{ color: 'var(--text-primary)' }}>
            <input
              type="checkbox"
              checked={checked}
              onChange={(e) => setChecked(e.target.checked)}
              className="h-4 w-4 rounded"
            />
            <span>{checkboxLabel}</span>
          </label>
        )}

        <div className="flex flex-col-reverse sm:flex-row sm:justify-end gap-2 pt-1">
          <button
            type="button"
            disabled={busy}
            onClick={onCancel}
            className="rounded-xl border px-4 py-2.5 text-xs font-semibold min-h-[44px]"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            {cancelLabel}
          </button>
          <button
            type="button"
            disabled={busy}
            onClick={() => void onConfirm({ note, checked })}
            className="rounded-xl px-4 py-2.5 text-xs font-semibold text-white min-h-[44px] disabled:opacity-50"
            style={{ backgroundColor: confirmBg }}
          >
            {busy ? 'Processing...' : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
