import { useCallback, useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { MobileFacultyDashboard } from '../../components/dashboards/MobileFacultyDashboard';
import { DesktopFacultyDashboard } from '../../components/dashboards/DesktopFacultyDashboard';
import type { TeacherDashboardData } from '../../components/dashboards/dashboardTypes';
import { useAuth } from '../../context/authContextValue';
import { useViewport } from '../../hooks/useViewport';
import { apiRequest } from '../../services/apiClient';
import type { TeacherTimetableResponse } from '../../types/timetable';

export type {
  TeacherAssignmentView,
  TeacherProfileView,
} from '../../components/dashboards/dashboardTypes';

export function TeacherDashboardPage() {
  const { user } = useAuth();
  const { isMobile } = useViewport();
  const [data, setData] = useState<TeacherDashboardData | null>(null);
  const [todaySchedule, setTodaySchedule] = useState<TeacherTimetableResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, sched] = await Promise.all([
        apiRequest<TeacherDashboardData>('/teacher/dashboard'),
        apiRequest<TeacherTimetableResponse>('/teacher/timetable/today').catch(() => null),
      ]);
      setData(res);
      setTodaySchedule(sched);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load teacher dashboard.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <AuthenticatedShell
      roleTitle="Teacher Portal"
      userTitle={data?.profile.fullName ?? user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-6">
        {loading && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            {[1, 2, 3].map((n) => (
              <div key={n} className="bento-card h-28 animate-pulse" />
            ))}
          </div>
        )}

        {error && (
          <div role="alert" className="bento-card p-5 flex items-center justify-between gap-3" style={{ borderColor: 'var(--status-error)' }}>
            <span className="text-sm" style={{ color: 'var(--status-error)' }}>{error}</span>
            <button type="button" onClick={() => void load()} className="inline-flex items-center gap-1.5 rounded-xl px-3 py-1.5 text-xs font-semibold border">
              <RefreshCw className="h-3.5 w-3.5" /> Retry
            </button>
          </div>
        )}

        {data && (
          isMobile ? (
            <MobileFacultyDashboard data={data} todaySchedule={todaySchedule} />
          ) : (
            <DesktopFacultyDashboard data={data} todaySchedule={todaySchedule} />
          )
        )}
      </div>
    </AuthenticatedShell>
  );
}
