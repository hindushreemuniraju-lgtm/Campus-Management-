import { useEffect, useState } from 'react';
import { UserCircle } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import { STUDENT_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { type StudentProfileView } from './StudentDashboardPage';

export function StudentProfilePage() {
  const { user } = useAuth();
  const [profile, setProfile] = useState<StudentProfileView | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    void (async () => {
      try {
        const res = await apiRequest<StudentProfileView>('/student/profile');
        setProfile(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Failed to load profile.');
      }
    })();
  }, []);

  return (
    <AuthenticatedShell
      roleTitle="Student Profile"
      userTitle={profile?.fullName ?? user?.loginIdentifier ?? 'Student'}
      navItems={STUDENT_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="bento-card p-6 space-y-4">
          <div className="flex items-center gap-2">
            <UserCircle className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Personal & Academic Profile
            </h2>
          </div>

          {error && <p role="alert" className="text-sm" style={{ color: 'var(--status-error)' }}>{error}</p>}

          {profile && (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 text-sm">
              <div>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>USN</p>
                <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.usn}</p>
              </div>
              <div>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Full Name</p>
                <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.fullName}</p>
              </div>
              <div>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Email</p>
                <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.email}</p>
              </div>
              <div>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Mobile</p>
                <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.mobileNumber}</p>
              </div>
              <div>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Academic Status</p>
                <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>{profile.status}</p>
              </div>
            </div>
          )}
        </div>

        {profile && (
          <div className="bento-card p-6 space-y-3">
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              Enrollment History ({profile.enrollmentHistory.length})
            </h3>
            {profile.enrollmentHistory.length === 0 ? (
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No enrollments recorded.</p>
            ) : (
              <div className="space-y-2">
                {profile.enrollmentHistory.map((en, idx) => (
                  <div
                    key={`${en.academicYearLabel}-${en.semesterNumber}-${idx}`}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-sm"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  >
                    <div>
                      <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                        {en.departmentCode} · {en.academicYearLabel} · Sem {en.semesterNumber} · Section {en.sectionName}
                      </span>
                      <span className="ml-2 text-xs" style={{ color: 'var(--text-secondary)' }}>
                        Enrolled {en.enrolledOn}
                      </span>
                    </div>
                    <span
                      className="text-xs font-medium"
                      style={{ color: en.active ? 'var(--status-success)' : 'var(--text-secondary)' }}
                    >
                      {en.active ? 'Active' : 'Historical'}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}
      </div>
    </AuthenticatedShell>
  );
}
