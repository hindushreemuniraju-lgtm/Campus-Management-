import { useCallback, useEffect, useMemo, useState } from 'react';
import { AlertTriangle, Calculator, CheckCircle2, ClipboardCheck, RefreshCw, XCircle } from 'lucide-react';
import { Bar, BarChart, Cell, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { STUDENT_NAV_ITEMS } from '../../components/layout/roleNavItems';
import {
  AttendanceEmptyState,
  AttendanceProgressRing,
} from '../../components/attendance/AttendanceWidgets';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import {
  calculateAdditionalClassesNeeded,
  calculateSkippableClasses,
  classifyAttendanceExact,
  getBandMeta,
  VTU_MIN_ATTENDANCE_PERCENTAGE,
} from '../../utils/attendancePolicy';
import type { PageResponse } from '../../types/auth';
import type {
  AttendanceStatus,
  StudentAttendanceRecordDto,
  StudentAttendanceSummaryDto,
} from '../../types/attendance';

export function StudentAttendancePage() {
  const { user } = useAuth();
  const [summary, setSummary] = useState<StudentAttendanceSummaryDto | null>(null);
  const [history, setHistory] = useState<StudentAttendanceRecordDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<'' | AttendanceStatus>('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [calcTargetId, setCalcTargetId] = useState<string>('OVERALL');
  const [simPresent, setSimPresent] = useState<number>(0);
  const [simTotal, setSimTotal] = useState<number>(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '15' });
      if (statusFilter) params.set('status', statusFilter);

      const [sum, hist] = await Promise.all([
        apiRequest<StudentAttendanceSummaryDto>('/student/attendance/summary'),
        apiRequest<PageResponse<StudentAttendanceRecordDto>>(`/student/attendance/history?${params.toString()}`),
      ]);
      setSummary(sum);
      setSimPresent(sum.totalPresent);
      setSimTotal(sum.totalConductedSessions);
      setHistory(hist.content);
      setTotalPages(hist.totalPages);
      setTotalElements(hist.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load attendance summary.');
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter]);

  useEffect(() => {
    void load();
  }, [load]);

  const minThreshold = summary?.minimumThresholdPercentage ?? VTU_MIN_ATTENDANCE_PERCENTAGE;

  const overallBand = useMemo(() => {
    if (!summary || !summary.hasAttendance) return getBandMeta('NO_ATTENDANCE_RECORDED');
    if (summary.policyBand) return getBandMeta(summary.policyBand);
    return classifyAttendanceExact(summary.totalPresent, summary.totalConductedSessions, minThreshold);
  }, [summary, minThreshold]);

  const simBand = useMemo(
    () => classifyAttendanceExact(simPresent, simTotal, minThreshold),
    [simPresent, simTotal, minThreshold],
  );
  const simPct = simTotal > 0 ? (simPresent * 100) / simTotal : 0;
  const simNeeded = calculateAdditionalClassesNeeded(simPresent, simTotal, minThreshold);
  const simSkippable = calculateSkippableClasses(simPresent, simTotal, minThreshold);

  const handleCalcTargetChange = (targetId: string) => {
    setCalcTargetId(targetId);
    if (!summary) return;
    if (targetId === 'OVERALL') {
      setSimPresent(summary.totalPresent);
      setSimTotal(summary.totalConductedSessions);
      return;
    }
    const found = summary.subjects.find((s) => s.subjectId === targetId);
    if (found) {
      setSimPresent(found.presentSessions);
      setSimTotal(found.totalSessions);
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="My Attendance"
      userTitle={user?.loginIdentifier ?? 'Student'}
      navItems={STUDENT_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <ClipboardCheck className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Attendance Overview & History
            </h2>
          </div>
          <button
            type="button"
            onClick={() => void load()}
            className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
        </div>

        {loading && <div className="bento-card h-40 animate-pulse" />}
        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        {summary && !summary.hasAttendance && (
          <AttendanceEmptyState
            title="No attendance recorded"
            description="Your attendance statistics and subject-wise breakdown will appear here once lecturers submit attendance for your scheduled classes."
          />
        )}

        {summary && summary.hasAttendance && (
          <>
            {summary.hasSubjectShortage && (
              <div
                role="alert"
                className="bento-card p-4 flex items-start gap-3 border"
                style={{ borderColor: 'var(--status-error)' }}
              >
                <AlertTriangle className="h-5 w-5 shrink-0 mt-0.5" style={{ color: 'var(--status-error)' }} />
                <div className="space-y-0.5 text-xs">
                  <p className="font-bold" style={{ color: 'var(--status-error)' }}>
                    Attendance Shortage in {summary.shortageSubjectsCount ?? 1} Subject(s)
                  </p>
                  <p style={{ color: 'var(--text-primary)' }}>
                    VTU requires at least {minThreshold}% attendance in each registered subject/course. Overall aggregate attendance does not override an individual subject shortage.
                  </p>
                </div>
              </div>
            )}

            <div className="bento-card p-6 flex flex-wrap items-center justify-between gap-6">
              <div className="flex items-center gap-5">
                <AttendanceProgressRing
                  percentage={Number(summary.overallPercentage)}
                  bandColor={overallBand.colorVar}
                />
                <div className="space-y-1">
                  <p className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                    Aggregate Attendance ({summary.totalPresent} / {summary.totalConductedSessions} classes)
                  </p>
                  <p className="text-xl font-bold" style={{ color: 'var(--text-primary)' }}>
                    {Number(summary.overallPercentage).toFixed(2)}%
                  </p>
                  <p className="text-xs font-semibold" style={{ color: overallBand.colorVar }}>
                    {overallBand.label} (VTU Minimum: {minThreshold}% per subject)
                  </p>
                </div>
              </div>

              <div className="grid grid-cols-3 gap-3 text-center text-xs">
                <div className="rounded-xl border p-3" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>{summary.totalConductedSessions}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Conducted</div>
                </div>
                <div className="rounded-xl border p-3" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="text-base font-bold" style={{ color: 'var(--status-success)' }}>{summary.totalPresent}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Present</div>
                </div>
                <div className="rounded-xl border p-3" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="text-base font-bold" style={{ color: 'var(--status-error)' }}>{summary.totalAbsent}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Absent</div>
                </div>
              </div>
            </div>

            <div className="bento-card p-4 text-[11px] flex flex-wrap items-center justify-between gap-2" style={{ color: 'var(--text-secondary)' }}>
              <span>
                <strong>VTU Policy:</strong> Minimum {minThreshold}% in each registered subject (85.00% satisfies the minimum).
                SmartCampus UI bands: <span style={{ color: 'var(--status-success)' }}>90%–100% Safe</span> ·{' '}
                <span style={{ color: 'var(--status-warning)' }}>85%–&lt;90% Close to Minimum</span> ·{' '}
                <span style={{ color: 'var(--status-error)' }}>&lt;85% Attendance Shortage</span> (UI recommendations).
              </span>
              <span>Any condonation remains separate, formally authorized, and audited.</span>
            </div>

            {summary.subjects.length > 0 && (
              <div className="bento-card p-5 space-y-3">
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Subject-Wise Attendance Chart (VTU {minThreshold}% Minimum)
                </h3>
                <div className="h-56 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={summary.subjects}>
                      <XAxis dataKey="subjectCode" stroke="var(--text-secondary)" fontSize={12} />
                      <YAxis domain={[0, 100]} stroke="var(--text-secondary)" fontSize={12} />
                      <Tooltip />
                      <ReferenceLine y={minThreshold} stroke="var(--status-error)" strokeDasharray="4 4" />
                      <Bar dataKey="percentage" radius={[8, 8, 0, 0]}>
                        {summary.subjects.map((sub) => {
                          const band = sub.policyBand
                            ? getBandMeta(sub.policyBand)
                            : classifyAttendanceExact(sub.presentSessions, sub.totalSessions, minThreshold);
                          return <Cell key={sub.subjectId} fill={band.colorVar} />;
                        })}
                      </Bar>
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            )}

            <div className="bento-card p-5 space-y-3">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Subject-Wise Attendance & Recovery Status
              </h3>
              <div className="space-y-3">
                {summary.subjects.map((sub) => {
                  const band = sub.policyBand
                    ? getBandMeta(sub.policyBand)
                    : classifyAttendanceExact(sub.presentSessions, sub.totalSessions, minThreshold);
                  const needed =
                    sub.additionalClassesNeeded ??
                    calculateAdditionalClassesNeeded(sub.presentSessions, sub.totalSessions, minThreshold);
                  const skippable =
                    sub.skippableClasses ??
                    calculateSkippableClasses(sub.presentSessions, sub.totalSessions, minThreshold);

                  return (
                    <div key={sub.subjectId} className="space-y-1.5 rounded-xl border p-3" style={{ borderColor: 'var(--border-subtle)' }}>
                      <div className="flex flex-wrap justify-between gap-2 text-xs">
                        <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                          {sub.subjectCode} — {sub.subjectName}
                        </span>
                        <span className="font-semibold" style={{ color: band.colorVar }}>
                          {sub.presentSessions}/{sub.totalSessions} ({Number(sub.percentage).toFixed(2)}%) · {band.label}
                        </span>
                      </div>
                      <div className="h-2 w-full rounded-full overflow-hidden" style={{ backgroundColor: 'var(--bg-main)' }}>
                        <div
                          className="h-full rounded-full transition-all"
                          style={{
                            width: `${Math.min(100, Number(sub.percentage))}%`,
                            backgroundColor: band.colorVar,
                          }}
                        />
                      </div>
                      <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                        {sub.totalSessions === 0
                          ? 'No Attendance Recorded'
                          : sub.belowThreshold
                            ? `Attend ${needed ?? 0} additional consecutive class(es) to reach ${minThreshold}%.`
                            : `Eligible — can miss up to ${skippable ?? 0} future class(es) while remaining at or above ${minThreshold}%.`}
                      </p>
                    </div>
                  );
                })}
              </div>
            </div>

            <div className="bento-card p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                  <Calculator className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
                  <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                    Attendance Recovery Calculator (VTU {minThreshold}%)
                  </h3>
                </div>
                <select
                  aria-label="Select subject for recovery calculator"
                  value={calcTargetId}
                  onChange={(e) => handleCalcTargetChange(e.target.value)}
                  className="rounded-xl border px-3 py-1.5 text-xs"
                  style={{
                    backgroundColor: 'var(--bg-main)',
                    borderColor: 'var(--border-subtle)',
                    color: 'var(--text-primary)',
                  }}
                >
                  <option value="OVERALL">Overall Aggregate</option>
                  {summary.subjects.map((s) => (
                    <option key={s.subjectId} value={s.subjectId}>
                      {s.subjectCode} — {s.subjectName}
                    </option>
                  ))}
                </select>
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3 text-xs">
                <label className="space-y-1">
                  <span style={{ color: 'var(--text-secondary)' }}>Classes Attended</span>
                  <input
                    type="number"
                    min={0}
                    max={simTotal}
                    value={simPresent}
                    onChange={(e) => {
                      const val = Math.max(0, Number(e.target.value) || 0);
                      setSimPresent(Math.min(val, simTotal));
                    }}
                    className="w-full rounded-xl border px-3 py-2 text-sm"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
                <label className="space-y-1">
                  <span style={{ color: 'var(--text-secondary)' }}>Conducted Classes</span>
                  <input
                    type="number"
                    min={0}
                    value={simTotal}
                    onChange={(e) => {
                      const val = Math.max(0, Number(e.target.value) || 0);
                      setSimTotal(val);
                      if (simPresent > val) setSimPresent(val);
                    }}
                    className="w-full rounded-xl border px-3 py-2 text-sm"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
                <div className="rounded-xl border p-3 flex flex-col justify-center" style={{ borderColor: 'var(--border-subtle)' }}>
                  <span className="font-bold text-sm" style={{ color: simBand.colorVar }}>
                    {simTotal === 0 ? 'No Attendance Recorded' : `${simPct.toFixed(2)}% · ${simBand.label}`}
                  </span>
                  <span className="mt-1" style={{ color: 'var(--text-secondary)' }}>
                    {simTotal === 0
                      ? 'Enter conducted classes (> 0) to calculate recovery.'
                      : simBand.band === 'ATTENDANCE_SHORTAGE'
                        ? `Need ${simNeeded ?? 0} consecutive class(es) to reach ${minThreshold}%.`
                        : `Can miss ${simSkippable ?? 0} future class(es) and stay ≥ ${minThreshold}%.`}
                  </span>
                </div>
              </div>
            </div>

            <div className="bento-card p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Attendance History ({totalElements})
                </h3>
                <select
                  aria-label="Filter attendance status"
                  value={statusFilter}
                  onChange={(e) => {
                    setPage(0);
                    setStatusFilter(e.target.value as '' | AttendanceStatus);
                  }}
                  className="rounded-xl border px-3 py-1.5 text-xs"
                  style={{
                    backgroundColor: 'var(--bg-main)',
                    borderColor: 'var(--border-subtle)',
                    color: 'var(--text-primary)',
                  }}
                >
                  <option value="">All Statuses</option>
                  <option value="PRESENT">PRESENT</option>
                  <option value="ABSENT">ABSENT</option>
                </select>
              </div>

              <div className="space-y-2">
                {history.map((rec) => (
                  <div
                    key={rec.recordId}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-sm"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  >
                    <div>
                      <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                        {rec.subjectCode} — {rec.subjectName}
                      </p>
                      <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                        {rec.classDate} ({rec.startTime.slice(0, 5)}–{rec.endTime.slice(0, 5)}) · {rec.lecturerName}
                      </p>
                    </div>
                    <span
                      className="inline-flex items-center gap-1 text-xs font-bold"
                      style={{ color: rec.status === 'PRESENT' ? 'var(--status-success)' : 'var(--status-error)' }}
                    >
                      {rec.status === 'PRESENT' ? <CheckCircle2 className="h-4 w-4" /> : <XCircle className="h-4 w-4" />}
                      {rec.status}
                    </span>
                  </div>
                ))}
              </div>

              <PaginationBar
                page={page}
                totalPages={totalPages}
                totalElements={totalElements}
                onPageChange={setPage}
              />
            </div>
          </>
        )}
      </div>
    </AuthenticatedShell>
  );
}
