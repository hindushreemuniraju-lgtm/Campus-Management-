import { useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CheckCircle2, KeyRound, Loader2 } from 'lucide-react';
import { apiRequest } from '../../services/apiClient';

export function ActivateAccountPage() {
  const [searchParams] = useSearchParams();
  const [identifier, setIdentifier] = useState(searchParams.get('identifier') ?? '');
  const [token, setToken] = useState(searchParams.get('token') ?? '');
  const [newPassword, setNewPassword] = useState('');
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [resending, setResending] = useState(false);
  const [resendMessage, setResendMessage] = useState<string | null>(null);

  async function handleResend() {
    if (!identifier.trim()) {
      setError('Enter your USN or Faculty ID first to request a new activation link.');
      return;
    }
    setResending(true);
    setError(null);
    setResendMessage(null);
    try {
      const res = await apiRequest<{ message: string }>('/auth/activation/resend', {
        method: 'POST',
        body: JSON.stringify({ identifier: identifier.trim() }),
      });
      setResendMessage(res.message);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to resend activation link.');
    } finally {
      setResending(false);
    }
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMessage(null);
    setLoading(true);
    try {
      const res = await apiRequest<{ message: string }>('/auth/activate', {
        method: 'POST',
        body: JSON.stringify({ identifier, token, newPassword }),
      });
      setMessage(res.message);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Activation failed.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="mx-auto max-w-md px-4 py-14">
      <div className="glass-surface rounded-[24px] p-7 space-y-5 shadow-xl">
        <div className="flex items-center gap-2.5">
          <KeyRound className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
          <h1 className="text-xl font-bold" style={{ color: 'var(--text-primary)' }}>
            Activate Your Account
          </h1>
        </div>

        {message && (
          <div
            role="status"
            className="rounded-xl p-3.5 text-sm flex items-start gap-2"
            style={{ backgroundColor: 'var(--status-success-soft)', color: 'var(--status-success)' }}
          >
            <CheckCircle2 className="h-4 w-4 shrink-0 mt-0.5" />
            <div>
              <p>{message}</p>
              <Link to="/login" className="font-semibold underline mt-1 inline-block">
                Proceed to Sign In
              </Link>
            </div>
          </div>
        )}

        {resendMessage && (
          <div
            role="status"
            className="rounded-xl p-3.5 text-sm"
            style={{ backgroundColor: 'var(--status-info-soft)', color: 'var(--status-info)' }}
          >
            {resendMessage}
          </div>
        )}

        {error && (
          <div
            role="alert"
            className="rounded-xl p-3.5 text-sm space-y-2"
            style={{ backgroundColor: 'var(--status-error-soft)', color: 'var(--status-error)' }}
          >
            <p>{error}</p>
            {error.toLowerCase().includes('expired') && (
              <button
                type="button"
                disabled={resending}
                onClick={() => void handleResend()}
                className="text-xs font-semibold underline"
              >
                {resending ? 'Requesting...' : 'Resend New Activation Link'}
              </button>
            )}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label htmlFor="act-id" className="block text-xs font-semibold mb-1" style={{ color: 'var(--text-secondary)' }}>
              USN or Faculty ID
            </label>
            <input
              id="act-id"
              required
              value={identifier}
              onChange={(e) => setIdentifier(e.target.value)}
              placeholder="e.g. 1XX26CS001"
              className="w-full rounded-xl px-3.5 py-2.5 text-sm border"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
          </div>
          <div>
            <label htmlFor="act-token" className="block text-xs font-semibold mb-1" style={{ color: 'var(--text-secondary)' }}>
              One-Time Activation Token
            </label>
            <input
              id="act-token"
              required
              value={token}
              onChange={(e) => setToken(e.target.value)}
              placeholder="Paste your one-time token"
              className="w-full rounded-xl px-3.5 py-2.5 text-sm border"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
          </div>
          <div>
            <label htmlFor="act-pass" className="block text-xs font-semibold mb-1" style={{ color: 'var(--text-secondary)' }}>
              Permanent Password (min 8 chars)
            </label>
            <input
              id="act-pass"
              type="password"
              required
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              placeholder="Choose a strong permanent password"
              className="w-full rounded-xl px-3.5 py-2.5 text-sm border"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="w-full inline-flex items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold text-white"
            style={{ background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))' }}
          >
            {loading && <Loader2 className="h-4 w-4 animate-spin" />}
            Activate &amp; Set Password
          </button>
        </form>

        <div className="flex items-center justify-between text-xs font-medium">
          <button
            type="button"
            disabled={resending}
            onClick={() => void handleResend()}
            className="hover:underline"
            style={{ color: 'var(--brand-primary)' }}
          >
            {resending ? 'Requesting...' : 'Resend Activation Link'}
          </button>
          <Link to="/login" className="hover:underline" style={{ color: 'var(--text-secondary)' }}>
            Back to Sign In
          </Link>
        </div>
      </div>
    </div>
  );
}
