import { useCallback, useEffect, useState } from 'react';
import { CalendarDays, ChevronLeft, ChevronRight, Download, Printer } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { DayScheduleList, WeeklyTimetableGrid } from '../../components/timetable/TimetableGrid';
import { useAuth } from '../../context/authContextValue';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import { TEACHING_DAYS, type DayOfWeek, type TeacherTimetableResponse } from '../../types/timetable';

function shiftDate(iso: string, days: number): string {
  const d = new Date(`${iso}T00:00:00`);
  d.setDate(d.getDate() + days);
  return d.toISOString().slice(0, 10);
}

export function TeacherTimetablePage() {
  const { user } = useAuth();
  const [data, setData] = useState<TeacherTimetableResponse | null>(null);
  const [weekAnchor, setWeekAnchor] = useState<string>('');
  const [viewMode, setViewMode] = useState<'week' | 'day'>('week');
  const [selectedDay, setSelectedDay] = useState<DayOfWeek>('MONDAY');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async (anchor: string) => {
    setLoading(true);
    setError(null);
    try {
      const qs = anchor ? `?weekStart=${anchor}` : '';
      const res = await apiRequest<TeacherTimetableResponse>(`/teacher/timetable${qs}`);
      setData(res);
      if (!anchor) {
        const dayIdx = new Date(`${res.today}T00:00:00`).getDay();
        if (dayIdx >= 1 && dayIdx <= 6) {
          setSelectedDay(TEACHING_DAYS[dayIdx - 1]);
        }
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load teaching schedule.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load(weekAnchor);
  }, [load, weekAnchor]);

  return (
    <AuthenticatedShell
      roleTitle="Teaching Timetable"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 print:hidden">
          <div className="flex items-center gap-2">
            <CalendarDays className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <div>
              <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
                Teaching Schedule
              </h2>
              {data && (
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                  Week {data.weekStart} to {data.weekEnd} · {data.totalWeeklyHours} hrs/week
                </p>
              )}
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {data && (
              <>
                <button
                  type="button"
                  onClick={() => setWeekAnchor(shiftDate(data.weekStart, -7))}
                  aria-label="Previous week"
                  className="rounded-xl border p-2"
                  style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  <ChevronLeft className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={() => setWeekAnchor('')}
                  className="rounded-xl border px-3 py-1.5 text-xs font-medium"
                  style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  Today
                </button>
                <button
                  type="button"
                  onClick={() => setWeekAnchor(shiftDate(data.weekStart, 7))}
                  aria-label="Next week"
                  className="rounded-xl border p-2"
                  style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  <ChevronRight className="h-4 w-4" />
                </button>
              </>
            )}
            <button
              type="button"
              onClick={() => setViewMode(viewMode === 'week' ? 'day' : 'week')}
              className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
            >
              {viewMode === 'week' ? 'Daily View' : 'Weekly Grid'}
            </button>
            <a
              href={`${getApiBaseUrl()}/teacher/timetable/export/csv`}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Download className="h-3.5 w-3.5" /> CSV
            </a>
            <button
              type="button"
              onClick={() => window.print()}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Printer className="h-3.5 w-3.5" /> Print
            </button>
          </div>
        </div>

        {loading && <div className="bento-card h-48 animate-pulse" />}
        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        {data && (
          <>
            {(data.currentClass || data.nextClass) && (
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                {data.currentClass && (
                  <div className="bento-card p-4" style={{ borderColor: 'var(--brand-primary)' }}>
                    <p className="text-[11px] font-bold uppercase" style={{ color: 'var(--brand-primary)' }}>
                      Current Class
                    </p>
                    <p className="font-semibold text-sm mt-1" style={{ color: 'var(--text-primary)' }}>
                      {data.currentClass.subjectCode} — {data.currentClass.subjectName}
                    </p>
                    <p className="text-xs mt-0.5" style={{ color: 'var(--text-secondary)' }}>
                      {data.currentClass.departmentCode} Sem {data.currentClass.semesterNumber} Sec {data.currentClass.sectionName} · {data.currentClass.classroomCode}
                    </p>
                  </div>
                )}
                {data.nextClass && (
                  <div className="bento-card p-4">
                    <p className="text-[11px] font-bold uppercase" style={{ color: 'var(--status-info)' }}>
                      Next Scheduled Class
                    </p>
                    <p className="font-semibold text-sm mt-1" style={{ color: 'var(--text-primary)' }}>
                      {data.nextClass.subjectCode} — {data.nextClass.subjectName}
                    </p>
                    <p className="text-xs mt-0.5" style={{ color: 'var(--text-secondary)' }}>
                      {data.nextClass.startTime.slice(0, 5)}–{data.nextClass.endTime.slice(0, 5)} · {data.nextClass.classroomCode}
                    </p>
                  </div>
                )}
              </div>
            )}

            {data.slots.length === 0 ? (
              <div className="bento-card p-8 text-center text-sm" style={{ color: 'var(--text-secondary)' }}>
                No published classes scheduled for you during this week.
              </div>
            ) : viewMode === 'week' ? (
              <WeeklyTimetableGrid periods={data.periods} slots={data.slots} />
            ) : (
              <div className="space-y-3">
                <div className="flex flex-wrap gap-2 print:hidden">
                  {TEACHING_DAYS.map((d) => (
                    <button
                      key={d}
                      type="button"
                      onClick={() => setSelectedDay(d)}
                      className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
                      style={{
                        backgroundColor: selectedDay === d ? 'var(--brand-primary)' : 'var(--bg-card)',
                        borderColor: selectedDay === d ? 'var(--brand-primary)' : 'var(--border-subtle)',
                        color: selectedDay === d ? '#FFFFFF' : 'var(--text-primary)',
                      }}
                    >
                      {d.slice(0, 3)}
                    </button>
                  ))}
                </div>
                <DayScheduleList day={selectedDay} periods={data.periods} slots={data.slots} />
              </div>
            )}
          </>
        )}
      </div>
    </AuthenticatedShell>
  );
}
