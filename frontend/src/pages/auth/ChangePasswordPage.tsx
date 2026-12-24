import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { apiRequest } from '../../services/apiClient';
import { useAuth } from '../../context/authContextValue';

export function ChangePasswordPage() {
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const { refreshUser } = useAuth();
  const navigate = useNavigate();

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      await apiRequest('/auth/change-password', {
        method: 'POST',
        body: JSON.stringify({ currentPassword, newPassword }),
      });
      await refreshUser();
      navigate('/login', { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to change password.');
    }
  }

  return (
    <div className="mx-auto max-w-md px-4 py-14">
      <div className="glass-surface rounded-[24px] p-7 space-y-5 shadow-xl">
        <h1 className="text-xl font-bold" style={{ color: 'var(--text-primary)' }}>
          Change Password
        </h1>
        <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
          Changing your password invalidates your current session and requires signing in again.
        </p>
        {error && (
          <div className="rounded-xl p-3 text-sm" style={{ backgroundColor: 'var(--status-error-soft)', color: 'var(--status-error)' }}>
            {error}
          </div>
        )}
        <form onSubmit={handleSubmit} className="space-y-4">
          <input
            type="password"
            required
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            placeholder="Current password"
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
            Update Password
          </button>
        </form>
      </div>
    </div>
  );
}
