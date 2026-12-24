import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { apiRequest } from '../../services/apiClient';

export function ForgotPasswordPage() {
  const [identifier, setIdentifier] = useState('');
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMessage(null);
    try {
      const res = await apiRequest<{ message: string }>('/auth/forgot-password', {
        method: 'POST',
        body: JSON.stringify({ identifier }),
      });
      setMessage(res.message);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Request failed.');
    }
  }

  return (
    <div className="mx-auto max-w-md px-4 py-14">
      <div className="glass-surface rounded-[24px] p-7 space-y-5 shadow-xl">
        <h1 className="text-xl font-bold" style={{ color: 'var(--text-primary)' }}>
          Password Recovery
        </h1>
        <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
          Production recovery channels await institutional configuration. In development, recovery
          events are audited using a mock delivery provider.
        </p>

        {message && (
          <div className="rounded-xl p-3 text-sm" style={{ backgroundColor: 'var(--status-info-soft)', color: 'var(--status-info)' }}>
            {message}
          </div>
        )}
        {error && (
          <div className="rounded-xl p-3 text-sm" style={{ backgroundColor: 'var(--status-error-soft)', color: 'var(--status-error)' }}>
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <input
            required
            value={identifier}
            onChange={(e) => setIdentifier(e.target.value)}
            placeholder="USN, Faculty ID, or Admin ID"
            className="w-full rounded-xl px-3.5 py-2.5 text-sm border"
            style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          />
          <button
            type="submit"
            className="w-full rounded-xl px-4 py-2.5 text-sm font-semibold text-white"
            style={{ background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))' }}
          >
            Request Reset
          </button>
        </form>

        <div className="flex justify-between text-xs" style={{ color: 'var(--brand-primary)' }}>
          <Link to="/reset-password" className="hover:underline">Have a reset token?</Link>
          <Link to="/login" className="hover:underline">Back to Sign In</Link>
        </div>
      </div>
    </div>
  );
}
