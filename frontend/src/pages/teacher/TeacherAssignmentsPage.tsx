import { useEffect, useState } from 'react';
import { BookOpen } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { type TeacherAssignmentView } from './TeacherDashboardPage';

export function TeacherAssignmentsPage() {
  const { user } = useAuth();
  const [assignments, setAssignments] = useState<TeacherAssignmentView[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    void (async () => {
      try {
        const res = await apiRequest<TeacherAssignmentView[]>('/teacher/assignments');
        setAssignments(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Failed to load assignments.');
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  return (
    <AuthenticatedShell
      roleTitle="Assigned Subjects"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="bento-card p-5 space-y-4">
        <div className="flex items-center gap-2">
          <BookOpen className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
          <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
            Assigned Subjects & Sections
          </h2>
        </div>

        {loading && <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading...</p>}
        {error && <p role="alert" className="text-sm" style={{ color: 'var(--status-error)' }}>{error}</p>}
        {!loading && !error && assignments.length === 0 && (
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No active teaching assignments.</p>
        )}

        <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
          {assignments.map((a) => (
            <div key={a.assignmentId} className="rounded-xl border p-4 text-sm" style={{ borderColor: 'var(--border-subtle)' }}>
              <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                {a.subjectCode} — {a.subjectName}
              </p>
              <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                {a.departmentCode} · {a.academicYearLabel} · Semester {a.semesterNumber} · Section {a.sectionName}
              </p>
              <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                Credits: {a.credits}
              </p>
            </div>
          ))}
        </div>
      </div>
    </AuthenticatedShell>
  );
}
