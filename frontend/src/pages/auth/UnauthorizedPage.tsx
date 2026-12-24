import { Link } from 'react-router-dom';
import { ShieldAlert } from 'lucide-react';

export function UnauthorizedPage() {
  return (
    <div className="mx-auto max-w-md px-4 py-16 text-center">
      <div className="bento-card p-8 space-y-4">
        <ShieldAlert className="h-10 w-10 mx-auto" style={{ color: 'var(--status-error)' }} />
        <h1 className="text-xl font-bold" style={{ color: 'var(--text-primary)' }}>
          Access Denied
        </h1>
        <p className="text-sm" style={{ color: 'var(--text-secondary)' }}>
          Your account role does not have permission to view this page.
        </p>
        <Link
          to="/"
          className="inline-block rounded-full px-5 py-2 text-sm font-semibold text-white"
          style={{ background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))' }}
        >
          Return Home
        </Link>
      </div>
    </div>
  );
}
