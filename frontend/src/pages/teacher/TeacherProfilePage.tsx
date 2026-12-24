import { useEffect, useState } from 'react';
import { UserCircle } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { type TeacherProfileView } from './TeacherDashboardPage';

export function TeacherProfilePage() {
  const { user } = useAuth();
  const [profile, setProfile] = useState<TeacherProfileView | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    void (async () => {
      try {
        const res = await apiRequest<TeacherProfileView>('/teacher/profile');
        setProfile(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Failed to load profile.');
      }
    })();
  }, []);

  return (
    <AuthenticatedShell
      roleTitle="Faculty Profile"
      userTitle={profile?.fullName ?? user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="bento-card p-6 space-y-4">
        <div className="flex items-center gap-2">
          <UserCircle className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
          <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
            Faculty Profile
          </h2>
        </div>

        {error && <p role="alert" className="text-sm" style={{ color: 'var(--status-error)' }}>{error}</p>}

        {profile && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 text-sm">
            <div>
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Faculty ID</p>
              <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.facultyId}</p>
            </div>
            <div>
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Full Name</p>
              <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.fullName}</p>
            </div>
            <div>
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Department</p>
              <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                {profile.departmentCode} — {profile.departmentName}
              </p>
            </div>
            <div>
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Designation</p>
              <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.designation}</p>
            </div>
            <div>
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Email</p>
              <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.email}</p>
            </div>
            <div>
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Mobile</p>
              <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.mobileNumber}</p>
            </div>
          </div>
        )}
      </div>
    </AuthenticatedShell>
  );
}
