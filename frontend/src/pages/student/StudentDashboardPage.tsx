import { useCallback, useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { STUDENT_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { MobileStudentDashboard } from '../../components/dashboards/MobileStudentDashboard';
import { DesktopStudentDashboard } from '../../components/dashboards/DesktopStudentDashboard';
import type { StudentDashboardData } from '../../components/dashboards/dashboardTypes';
import { useAuth } from '../../context/authContextValue';
import { useViewport } from '../../hooks/useViewport';
import { apiRequest } from '../../services/apiClient';
import type { StudentTimetableResponse } from '../../types/timetable';
import type { StudentAttendanceSummaryDto } from '../../types/attendance';
import type { StudentMarksSummaryDto } from '../../types/examination';

export type {
  ActiveEnrollmentView,
  StudentProfileView,
  StudentSubjectView,
} from '../../components/dashboards/dashboardTypes';

export function StudentDashboardPage() {
  const { user } = useAuth();
  const { isMobile } = useViewport();
  const [data, setData] = useState<StudentDashboardData | null>(null);
  const [todaySchedule, setTodaySchedule] = useState<StudentTimetableResponse | null>(null);
  const [attendance, setAttendance] = useState<StudentAttendanceSummaryDto | null>(null);
  const [marks, setMarks] = useState<StudentMarksSummaryDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, sched, att, mk] = await Promise.all([
        apiRequest<StudentDashboardData>('/student/dashboard'),
        apiRequest<StudentTimetableResponse>('/student/timetable/today').catch(() => null),
        apiRequest<StudentAttendanceSummaryDto>('/student/attendance/summary').catch(() => null),
        apiRequest<StudentMarksSummaryDto>('/student/marks/summary').catch(() => null),
      ]);
      setData(res);
      setTodaySchedule(sched);
      setAttendance(att);
      setMarks(mk);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load student dashboard.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <AuthenticatedShell
      roleTitle="Student Portal"
      userTitle={data?.profile.fullName ?? user?.loginIdentifier ?? 'Student'}
      navItems={STUDENT_NAV_ITEMS}
    >
      <div className="space-y-6">
        {loading && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            {[1, 2].map((n) => (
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
            <MobileStudentDashboard
              data={data}
              todaySchedule={todaySchedule}
              attendance={attendance}
              marks={marks}
            />
          ) : (
            <DesktopStudentDashboard
              data={data}
              todaySchedule={todaySchedule}
              attendance={attendance}
              marks={marks}
            />
          )
        )}
      </div>
    </AuthenticatedShell>
  );
}
