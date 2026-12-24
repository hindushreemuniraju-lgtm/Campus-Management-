import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, Clock, Download, Lock, RefreshCw, ShieldAlert } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { StatCard } from '../../components/dashboard/StatCard';
import { PaginationBar } from '../../components/common/PaginationBar';
import { CorrectionStatusBadge } from '../../components/attendance/AttendanceCorrectionCountdown';
import { useAuth } from '../../context/authContextValue';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type {
  AdminCorrectionOverviewDto,
  CorrectionAuditViewDto,
  CorrectionRequestViewDto,
} from '../../types/correction';

export function AdminCorrectionsPage() {
  const { user } = useAuth();
  const [overview, setOverview] = useState<AdminCorrectionOverviewDto | null>(null);
  const [auditRows, setAuditRows] = useState<CorrectionAuditViewDto[]>([]);
  const [requests, setRequests] = useState<CorrectionRequestViewDto[]>([]);
  const [auditPage, setAuditPage] = useState(0);
  const [auditTotalPages, setAuditTotalPages] = useState(0);
  const [auditTotal, setAuditTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, auditRes, reqRes] = await Promise.all([
        apiRequest<AdminCorrectionOverviewDto>('/admin/attendance/corrections/overview'),
        apiRequest<PageResponse<CorrectionAuditViewDto>>(`/admin/attendance/corrections/audit?page=${auditPage}&size=15`),
        apiRequest<PageResponse<CorrectionRequestViewDto>>('/admin/attendance/corrections/requests?page=0&size=15'),
      ]);
      setOverview(ov);
      setAuditRows(auditRes.content ?? []);
      setAuditTotalPages(auditRes.totalPages ?? 0);
      setAuditTotal(auditRes.totalElements ?? 0);
      setRequests(reqRes.content ?? []);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load correction audit.');
    } finally {
      setLoading(false);
    }
  }, [auditPage]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <AuthenticatedShell
      roleTitle="Correction Audit (Read-Only)"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <ShieldAlert className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Attendance Correction Oversight (Read-Only)
            </h2>
          </div>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => void load()}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
            <a
              href={`${getApiBaseUrl()}/admin/attendance/corrections/export/csv`}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Download className="h-3.5 w-3.5" /> CSV
            </a>
            <a
              href={`${getApiBaseUrl()}/admin/attendance/corrections/export/xlsx`}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Download className="h-3.5 w-3.5" /> Excel
            </a>
          </div>
        </div>

        {loading && <div className="bento-card h-36 animate-pulse" />}
        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        {overview && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard label="Pending Requests" value={overview.pendingRequests} icon={Clock} />
            <StatCard label="Approved Requests" value={overview.approvedRequests} icon={CheckCircle2} />
            <StatCard label="Expired / Locked" value={overview.expiredRequests} icon={Lock} />
            <StatCard label="Direct Lecturer Corrections" value={overview.directCorrections} icon={ShieldAlert} />
          </div>
        )}

        <div className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Append-Only Correction Audit Log ({auditTotal})
          </h3>
          {auditRows.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No attendance corrections recorded yet.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                    <th className="py-2 pr-3">USN</th>
                    <th className="py-2 pr-3">Student</th>
                    <th className="py-2 pr-3">Subject & Date</th>
                    <th className="py-2 pr-3">Lecturer</th>
                    <th className="py-2 pr-3">Transition</th>
                    <th className="py-2 pr-3">Origin</th>
                    <th className="py-2">Reason</th>
                  </tr>
                </thead>
                <tbody>
                  {auditRows.map((a) => (
                    <tr key={a.id} className="border-b" style={{ borderColor: 'var(--border-subtle)' }}>
                      <td className="py-2 pr-3 font-semibold" style={{ color: 'var(--text-primary)' }}>{a.usn}</td>
                      <td className="py-2 pr-3" style={{ color: 'var(--text-primary)' }}>{a.studentName}</td>
                      <td className="py-2 pr-3" style={{ color: 'var(--text-secondary)' }}>{a.subjectCode} ({a.classDate})</td>
                      <td className="py-2 pr-3" style={{ color: 'var(--text-secondary)' }}>{a.facultyId}</td>
                      <td className="py-2 pr-3 font-semibold" style={{ color: 'var(--status-success)' }}>
                        {a.previousStatus} → {a.newStatus}
                      </td>
                      <td className="py-2 pr-3" style={{ color: 'var(--text-secondary)' }}>{a.correctionOrigin}</td>
                      <td className="py-2" style={{ color: 'var(--text-primary)' }}>{a.correctionReason}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <PaginationBar page={auditPage} totalPages={auditTotalPages} totalElements={auditTotal} onPageChange={setAuditPage} />
        </div>

        <div className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Recent Correction Requests ({requests.length})
          </h3>
          {requests.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No correction requests found.</p>
          ) : (
            <div className="space-y-2">
              {requests.map((r) => (
                <div key={r.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--border-subtle)' }}>
                  <span style={{ color: 'var(--text-primary)' }}>
                    <strong>{r.usn}</strong> · {r.subjectCode} ({r.classDate}) · Lecturer: {r.facultyId}
                  </span>
                  <CorrectionStatusBadge status={r.requestStatus} />
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </AuthenticatedShell>
  );
}
