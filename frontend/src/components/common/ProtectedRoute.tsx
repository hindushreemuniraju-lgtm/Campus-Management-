import { Navigate } from 'react-router-dom';
import { useAuth } from '../../context/authContextValue';
import type { UserRole } from '../../types/auth';

interface ProtectedRouteProps {
  allowedRoles?: UserRole[];
  allowPasswordChange?: boolean;
  children: React.ReactNode;
}

export function ProtectedRoute({
  allowedRoles,
  allowPasswordChange = false,
  children,
}: ProtectedRouteProps) {
  const { user, loading } = useAuth();

  if (loading) {
    return (
      <div className="mx-auto max-w-md px-4 py-20 text-center">
        <div className="bento-card p-6 text-sm" style={{ color: 'var(--text-secondary)' }}>
          Verifying session...
        </div>
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/login" replace />;
  }

  if (user.mustChangePassword && !allowPasswordChange) {
    return <Navigate to="/change-password" replace />;
  }

  if (allowedRoles && !allowedRoles.some((r) => user.roles.includes(r))) {
    return <Navigate to="/unauthorized" replace />;
  }

  return <>{children}</>;
}
