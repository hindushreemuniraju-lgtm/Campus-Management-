import { useCallback, useEffect, useState } from 'react';
import { ClipboardCheck, Download, Printer, RefreshCw, Users } from 'lucide-react';
import { Bar, BarChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { StatCard } from '../../components/dashboard/StatCard';
import { useAuth } from '../../context/authContextValue';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import { classifyAttendanceExact, getBandMeta } from '../../utils/attendancePolicy';
import type {
  AdminAttendanceOverviewDto,
  AdminStudentAttendanceReportRowDto,
} from '../../types/attendance';

export function AdminAttendancePage() {
  const { user } = useAuth();
  const [overview, setOverview] = useState<AdminAttendanceOverviewDto | null>(null);
  const [rows, setRows] = useState<AdminStudentAttendanceReportRowDto[]>([]);
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams();
      if (fromDate) params.set('fromDate', fromDate);
      if (toDate) params.set('toDate', toDate);
      const qs = params.toString() ? `?${params.toString()}` : '';

      const [ov, rep] = await Promise.all([
        apiRequest<AdminAttendanceOverviewDto>(`/admin/attendance/overview${qs}`),
        apiRequest<AdminStudentAttendanceReportRowDto[]>(`/admin/attendance/reports${qs}`),
      ]);
      setOverview(ov);
      setRows(rep);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load attendance reports.');
    } finally {
      setLoading(false);
    }
  }, [fromDate, toDate]);

  useEffect(() => {
    void load();
  }, [load]);

  const exportQuery = new URLSearchParams();
  if (fromDate) exportQuery.set('fromDate', fromDate);
  if (toDate) exportQuery.set('toDate', toDate);
  const exportQs = exportQuery.toString() ? `?${exportQuery.toString()}` : '';

  return (
    <AuthenticatedShell
      roleTitle="Attendance Oversight"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 print:hidden">
          <div className="flex items-center gap-2">
            <ClipboardCheck className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Attendance Oversight & Reports (Read-Only)
            </h2>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <input
              aria-label="From date"
              type="date"
              value={fromDate}
              onChange={(e) => setFromDate(e.target.value)}
              className="rounded-xl border px-3 py-1.5 text-xs"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
            <input
              aria-label="To date"
              type="date"
              value={toDate}
              onChange={(e) => setToDate(e.target.value)}
              className="rounded-xl border px-3 py-1.5 text-xs"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
            <button
              type="button"
              onClick={() => void load()}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
            <a
              href={`${getApiBaseUrl()}/admin/attendance/reports/export/csv${exportQs}`}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Download className="h-3.5 w-3.5" /> CSV
            </a>
            <a
              href={`${getApiBaseUrl()}/admin/attendance/reports/export/xlsx${exportQs}`}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Download className="h-3.5 w-3.5" /> Excel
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

        {loading && <div className="bento-card h-36 animate-pulse" />}
        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        {overview && (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard label="Submitted Sessions" value={overview.submittedSessions} icon={ClipboardCheck} />
              <StatCard label="Draft Registers" value={overview.draftSessions} icon={ClipboardCheck} />
              <StatCard label="Submitted Student Marks" value={overview.totalSubmittedStudentMarks} icon={Users} />
              <StatCard
                label={`Attendance Shortage (<${overview.minimumThresholdPercentage}%)`}
                value={overview.lowAttendanceStudentsCount}
                icon={Users}
              />
            </div>

            {overview.byDepartment.length > 0 && (
              <div className="bento-card p-5 space-y-3">
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Department-Wise Attendance Percentage
                </h3>
                <div className="h-56 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={overview.byDepartment}>
                      <XAxis dataKey="departmentCode" />
                      <YAxis domain={[0, 100]} />
                      <Tooltip />
                      <Bar dataKey="percentage" fill="var(--brand-primary)" radius={[8, 8, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            )}
          </>
        )}

        <div className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Student Attendance Summary Report ({rows.length})
          </h3>
          {rows.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              No submitted attendance records match the current filter.
            </p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b text-xs" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                    <th className="py-2 pr-4">USN</th>
                    <th className="py-2 pr-4">Student</th>
                    <th className="py-2 pr-4">Present / Total</th>
                    <th className="py-2 pr-4">Percentage</th>
                    <th className="py-2">Indicator</th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((r) => {
                    const band = r.policyBand
                      ? getBandMeta(r.policyBand)
                      : classifyAttendanceExact(r.presentSessions, r.totalSessions, overview?.minimumThresholdPercentage);
                    return (
                      <tr key={r.studentId} className="border-b" style={{ borderColor: 'var(--border-subtle)' }}>
                        <td className="py-2 pr-4 font-semibold" style={{ color: 'var(--text-primary)' }}>{r.usn}</td>
                        <td className="py-2 pr-4" style={{ color: 'var(--text-primary)' }}>{r.studentName}</td>
                        <td className="py-2 pr-4 text-xs" style={{ color: 'var(--text-secondary)' }}>
                          {r.presentSessions} / {r.totalSessions}
                        </td>
                        <td className="py-2 pr-4 font-semibold" style={{ color: 'var(--text-primary)' }}>
                          {Number(r.percentage).toFixed(2)}%
                        </td>
                        <td className="py-2 text-xs font-semibold" style={{ color: band.colorVar }}>
                          {band.label}
                          {r.hasSubjectShortage && r.shortageSubjectsCount ? ` (${r.shortageSubjectsCount} subj)` : ''}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </AuthenticatedShell>
  );
}
