import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Calendar, CheckCircle2, ClipboardCheck, Clock, RefreshCw } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { AttendanceEmptyState } from '../../components/attendance/AttendanceWidgets';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import { todayLocalIsoDate } from '../../utils/calendarDate';
import { classifyAttendanceExact } from '../../utils/attendancePolicy';
import type {
  AttendanceSessionDetailDto,
  AttendanceSessionSummaryDto,
  EligibleClassDto,
} from '../../types/attendance';

export function TeacherAttendancePage() {
  const { user } = useAuth();
  const navigate = useNavigate();

  const [selectedDate, setSelectedDate] = useState(() => todayLocalIsoDate());
  const [eligible, setEligible] = useState<EligibleClassDto[]>([]);
  const [sessions, setSessions] = useState<AttendanceSessionSummaryDto[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [openingId, setOpeningId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [elig, sessPage] = await Promise.all([
        apiRequest<EligibleClassDto[]>(`/teacher/attendance/eligible-classes?date=${selectedDate}`),
        apiRequest<PageResponse<AttendanceSessionSummaryDto>>(
          `/teacher/attendance/sessions?page=${page}&size=10`,
        ),
      ]);
      setEligible(elig);
      setSessions(sessPage.content);
      setTotalPages(sessPage.totalPages);
      setTotalElements(sessPage.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load attendance sessions.');
    } finally {
      setLoading(false);
    }
  }, [selectedDate, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const openRegister = async (item: EligibleClassDto) => {
    if (item.existingSessionId) {
      navigate(`/teacher/attendance/session/${item.existingSessionId}`);
      return;
    }
    setOpeningId(item.timetableEntryId);
    setError(null);
    try {
      const created = await apiRequest<AttendanceSessionDetailDto>('/teacher/attendance/sessions', {
        method: 'POST',
        body: JSON.stringify({
          timetableEntryId: item.timetableEntryId,
          classDate: item.classDate,
        }),
      });
      navigate(`/teacher/attendance/session/${created.session.id}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to open attendance register.');
    } finally {
      setOpeningId(null);
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Attendance Management"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <ClipboardCheck className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Eligible Classes & Registers
            </h2>
          </div>

          <div className="flex items-center gap-2">
            <label htmlFor="att-date" className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
              Class Date
            </label>
            <input
              id="att-date"
              type="date"
              value={selectedDate}
              onChange={(e) => setSelectedDate(e.target.value)}
              className="rounded-xl border px-3 py-1.5 text-xs"
              style={{
                backgroundColor: 'var(--bg-card)',
                borderColor: 'var(--border-subtle)',
                color: 'var(--text-primary)',
              }}
            />
            <button
              type="button"
              onClick={() => void load()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
          </div>
        </div>

        {error && (
          <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>
            {error}
          </div>
        )}

        {loading ? (
          <div className="bento-card h-36 animate-pulse" />
        ) : error ? null : eligible.length === 0 ? (
          <AttendanceEmptyState
            title={`No Eligible Classes for ${selectedDate}`}
            description="Only published teaching classes that have started on or within the permitted submission window appear here."
          />
        ) : (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            {eligible.map((item) => (
              <div key={item.timetableEntryId} className="bento-card p-5 space-y-3">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                      {item.departmentCode} · Sem {item.semesterNumber} · Section {item.sectionName}
                    </p>
                    <h3 className="text-base font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>
                      {item.subjectCode} — {item.subjectName}
                    </h3>
                  </div>
                  <span
                    className="rounded-full border px-2.5 py-0.5 text-[11px] font-semibold"
                    style={{
                      borderColor:
                        item.existingStatus === 'SUBMITTED'
                          ? 'var(--status-success)'
                          : 'var(--status-warning)',
                      color:
                        item.existingStatus === 'SUBMITTED'
                          ? 'var(--status-success)'
                          : 'var(--status-warning)',
                    }}
                  >
                    {item.existingStatus ?? 'NOT STARTED'}
                  </span>
                </div>

                <div className="flex flex-wrap gap-3 text-xs" style={{ color: 'var(--text-secondary)' }}>
                  <span className="inline-flex items-center gap-1">
                    <Clock className="h-3.5 w-3.5" /> {item.startTime.slice(0, 5)}–{item.endTime.slice(0, 5)} ({item.periodLabel})
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <Calendar className="h-3.5 w-3.5" /> {item.classroomCode} · {item.enrolledStudentCount} students
                  </span>
                </div>

                <button
                  type="button"
                  disabled={openingId === item.timetableEntryId}
                  onClick={() => void openRegister(item)}
                  className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
                  style={{ backgroundColor: 'var(--brand-primary)' }}
                >
                  {item.existingStatus === 'SUBMITTED' ? 'View Submitted Register' : 'Open Attendance Register'}
                </button>
              </div>
            ))}
          </div>
        )}

        <div className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Recent Attendance Sessions ({totalElements})
          </h3>
          {sessions.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              No attendance registers recorded yet.
            </p>
          ) : (
            <div className="space-y-2">
              {sessions.map((s) => (
                <div
                  key={s.id}
                  className="flex flex-wrap items-center justify-between gap-3 rounded-xl border p-3 text-sm"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                        {s.subjectCode} · {s.departmentCode} Sem {s.semesterNumber} Sec {s.sectionName}
                      </span>
                      <span
                        className="inline-flex items-center gap-1 text-xs font-semibold"
                        style={{
                          color:
                            s.sessionStatus === 'SUBMITTED'
                              ? 'var(--status-success)'
                              : 'var(--status-warning)',
                        }}
                      >
                        {s.sessionStatus === 'SUBMITTED' && <CheckCircle2 className="h-3.5 w-3.5" />}
                        {s.sessionStatus}
                      </span>
                    </div>
                    <p className="text-xs mt-0.5" style={{ color: 'var(--text-secondary)' }}>
                      {s.classDate} ({s.startTime.slice(0, 5)}–{s.endTime.slice(0, 5)}) · Present: {s.presentCount}/{s.totalStudents} · Absent: {s.absentCount}
                      {s.sessionStatus === 'SUBMITTED' && s.totalStudents > 0 && (() => {
                        const pct = ((s.presentCount * 100) / s.totalStudents).toFixed(1);
                        const band = classifyAttendanceExact(s.presentCount, s.totalStudents);
                        return (
                          <span className="ml-1.5 font-semibold" style={{ color: band.colorVar }}>
                            ({pct}% · {band.label})
                          </span>
                        );
                      })()}
                    </p>
                  </div>
                  <Link
                    to={`/teacher/attendance/session/${s.id}`}
                    className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
                    style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                  >
                    {s.sessionStatus === 'SUBMITTED' ? 'View Register' : 'Continue Draft'}
                  </Link>
                </div>
              ))}
            </div>
          )}

          <PaginationBar
            page={page}
            totalPages={totalPages}
            totalElements={totalElements}
            onPageChange={setPage}
          />
        </div>
      </div>
    </AuthenticatedShell>
  );
}
