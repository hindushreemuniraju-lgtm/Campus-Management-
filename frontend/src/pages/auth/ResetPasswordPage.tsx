import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { apiRequest } from '../../services/apiClient';

export function ResetPasswordPage() {
  const [token, setToken] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setMessage(null);
    try {
      const res = await apiRequest<{ message: string }>('/auth/reset-password', {
        method: 'POST',
        body: JSON.stringify({ token, newPassword }),
      });
      setMessage(res.message);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Reset failed.');
    }
  }

  return (
    <div className="mx-auto max-w-md px-4 py-14">
      <div className="glass-surface rounded-[24px] p-7 space-y-5 shadow-xl">
        <h1 className="text-xl font-bold" style={{ color: 'var(--text-primary)' }}>
          Set New Password
        </h1>
        {message && (
          <div className="rounded-xl p-3 text-sm" style={{ backgroundColor: 'var(--status-success-soft)', color: 'var(--status-success)' }}>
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
            value={token}
            onChange={(e) => setToken(e.target.value)}
            placeholder="One-time reset token"
            className="w-full rounded-xl px-3.5 py-2.5 text-sm border"
            style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          />
          <input
            type="password"
            required
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            placeholder="New password (min 8 chars)"
            className="w-full rounded-xl px-3.5 py-2.5 text-sm border"
            style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          />
          <button
            type="submit"
            className="w-full rounded-xl px-4 py-2.5 text-sm font-semibold text-white"
            style={{ background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))' }}
          >
            Reset Password
          </button>
        </form>
        <Link to="/login" className="block text-center text-xs hover:underline" style={{ color: 'var(--brand-primary)' }}>
          Back to Sign In
        </Link>
      </div>
    </div>
  );
}
