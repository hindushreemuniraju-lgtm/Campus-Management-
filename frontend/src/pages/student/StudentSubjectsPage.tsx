import { useEffect, useState } from 'react';
import { BookOpen } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import { STUDENT_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { type StudentSubjectView } from './StudentDashboardPage';

export function StudentSubjectsPage() {
  const { user } = useAuth();
  const [subjects, setSubjects] = useState<StudentSubjectView[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    void (async () => {
      try {
        const res = await apiRequest<StudentSubjectView[]>('/student/subjects');
        setSubjects(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Failed to load subjects.');
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  return (
    <AuthenticatedShell
      roleTitle="My Subjects"
      userTitle={user?.loginIdentifier ?? 'Student'}
      navItems={STUDENT_NAV_ITEMS}
    >
      <div className="bento-card p-5 space-y-4">
        <div className="flex items-center gap-2">
          <BookOpen className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
          <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
            Registered Subjects & Lecturers
          </h2>
        </div>

        {loading && <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading...</p>}
        {error && <p role="alert" className="text-sm" style={{ color: 'var(--status-error)' }}>{error}</p>}
        {!loading && !error && subjects.length === 0 && (
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No subjects assigned to your active section.</p>
        )}

        <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
          {subjects.map((s) => (
            <div key={`${s.subjectCode}-${s.facultyId}`} className="rounded-xl border p-4 text-sm" style={{ borderColor: 'var(--border-subtle)' }}>
              <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                {s.subjectCode} — {s.subjectName}
              </p>
              <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                Lecturer: {s.lecturerName} ({s.facultyId})
              </p>
              <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                {s.credits} Credits · {s.subjectType}
              </p>
            </div>
          ))}
        </div>
      </div>
    </AuthenticatedShell>
  );
}
