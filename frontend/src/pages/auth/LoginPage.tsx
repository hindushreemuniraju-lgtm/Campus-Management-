import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Eye, EyeOff, KeyRound, Loader2, LogIn } from 'lucide-react';
import { motion } from 'motion/react';
import { fadeUpVariant } from '../../animations/variants';
import { SmartCampusLogo } from '../../components/common/SmartCampusLogo';
import { useAuth } from '../../context/authContextValue';

export function LoginPage() {
  const [identifier, setIdentifier] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const { login } = useAuth();
  const navigate = useNavigate();

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    if (!identifier.trim() || !password) {
      setError('Please enter both your login identifier and password.');
      return;
    }
    setSubmitting(true);
    try {
      const session = await login(identifier.trim(), password);
      if (session.mustChangePassword) {
        navigate('/change-password', { replace: true });
        return;
      }
      if (session.roles.includes('ADMIN')) {
        navigate('/admin/dashboard', { replace: true });
      } else if (session.roles.includes('TEACHER')) {
        navigate('/teacher/dashboard', { replace: true });
      } else {
        navigate('/student/dashboard', { replace: true });
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to sign in.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="relative flex min-h-[calc(100vh-12rem)] items-center justify-center px-4 py-12">
      <div
        aria-hidden="true"
        className="pointer-events-none absolute top-10 left-1/2 -translate-x-1/2 h-80 w-[34rem] rounded-full opacity-30 blur-3xl"
        style={{
          background: 'radial-gradient(circle, var(--brand-primary), var(--brand-secondary), transparent 70%)',
        }}
      />

      <motion.div
        variants={fadeUpVariant}
        initial="hidden"
        animate="visible"
        className="relative w-full max-w-md glass-surface rounded-[24px] p-7 sm:p-8 shadow-xl space-y-6"
      >
        <div className="flex flex-col items-center text-center gap-3">
          <SmartCampusLogo size={42} showText={false} />
          <div>
            <h1 className="text-2xl font-bold tracking-tight" style={{ color: 'var(--text-primary)' }}>
              Sign in to SmartCampus
            </h1>
            <p className="mt-1 text-sm" style={{ color: 'var(--text-secondary)' }}>
              Enter your USN, Faculty ID, or Administrator ID
            </p>
          </div>
        </div>

        {error && (
          <div
            role="alert"
            className="rounded-xl px-4 py-3 text-sm font-medium border"
            style={{
              backgroundColor: 'var(--status-error-soft)',
              color: 'var(--status-error)',
              borderColor: 'var(--status-error)',
            }}
          >
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div className="space-y-1.5">
            <label
              htmlFor="login-identifier"
              className="block text-xs font-semibold uppercase tracking-wider"
              style={{ color: 'var(--text-secondary)' }}
            >
              USN / Faculty ID / Admin ID
            </label>
            <input
              id="login-identifier"
              type="text"
              autoComplete="username"
              value={identifier}
              onChange={(e) => setIdentifier(e.target.value)}
              placeholder="e.g. 1XX26CS001 or FAC104"
              className="w-full rounded-xl px-3.5 py-2.5 text-sm border outline-none transition-colors"
              style={{
                backgroundColor: 'var(--bg-card)',
                borderColor: 'var(--border-subtle)',
                color: 'var(--text-primary)',
              }}
            />
          </div>

          <div className="space-y-1.5">
            <label
              htmlFor="login-password"
              className="block text-xs font-semibold uppercase tracking-wider"
              style={{ color: 'var(--text-secondary)' }}
            >
              Password
            </label>
            <div className="relative">
              <input
                id="login-password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Enter your password"
                className="w-full rounded-xl px-3.5 py-2.5 pr-10 text-sm border outline-none transition-colors"
                style={{
                  backgroundColor: 'var(--bg-card)',
                  borderColor: 'var(--border-subtle)',
                  color: 'var(--text-primary)',
                }}
              />
              <button
                type="button"
                onClick={() => setShowPassword((prev) => !prev)}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 p-1 rounded-lg"
                style={{ color: 'var(--text-secondary)' }}
              >
                {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="w-full inline-flex items-center justify-center gap-2 rounded-xl px-4 py-3 text-sm font-semibold text-white shadow-md transition-transform active:scale-[0.99] disabled:opacity-60"
            style={{
              background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))',
            }}
          >
            {submitting ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                Signing in...
              </>
            ) : (
              <>
                <LogIn className="h-4 w-4" aria-hidden="true" />
                Sign In
              </>
            )}
          </button>
        </form>

        <div
          className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t text-xs font-medium"
          style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
        >
          <Link to="/activate" className="inline-flex items-center gap-1 hover:underline">
            <KeyRound className="h-3.5 w-3.5" aria-hidden="true" />
            Activate Account
          </Link>
          <Link to="/forgot-password" className="hover:underline">
            Forgot Password?
          </Link>
        </div>
      </motion.div>
    </div>
  );
}
