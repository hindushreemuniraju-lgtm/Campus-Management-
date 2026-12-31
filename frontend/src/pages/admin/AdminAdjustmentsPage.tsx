import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, RefreshCw, ShieldCheck } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type {
  AdjustmentApprovalMode,
  AdjustmentPolicyDto,
  AdjustmentStatus,
  AdminAdjustmentDashboardDto,
  ClassAdjustmentDto,
} from '../../types/timetable';

export function AdminAdjustmentsPage() {
  const { user } = useAuth();
  const [dashboard, setDashboard] = useState<AdminAdjustmentDashboardDto | null>(null);
  const [requests, setRequests] = useState<ClassAdjustmentDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<AdjustmentStatus | ''>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const q = statusFilter ? `?status=${statusFilter}&page=0&size=30` : '?page=0&size=30';
      const [dash, list] = await Promise.all([
        apiRequest<AdminAdjustmentDashboardDto>('/admin/adjustments/dashboard'),
        apiRequest<PageResponse<ClassAdjustmentDto>>(`/admin/adjustments${q}`),
      ]);
      setDashboard(dash);
      setRequests(list.content ?? []);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load class adjustment dashboard.');
    } finally {
      setLoading(false);
    }
  }, [statusFilter]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const toggleMode = async (mode: AdjustmentApprovalMode) => {
    if (!dashboard) return;
    setError(null);
    setFeedback(null);
    try {
      await apiRequest<AdjustmentPolicyDto>('/admin/adjustments/policy', {
        method: 'PATCH',
        body: JSON.stringify({
          approvalMode: mode,
          allowCrossSectionExchange: dashboard.policy.allowCrossSectionExchange,
          expiryHoursBeforeClass: dashboard.policy.expiryHoursBeforeClass,
        }),
      });
      setFeedback(`Approval policy updated to ${mode}.`);
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update policy.');
    }
  };

  const approveRequest = async (id: string) => {
    setError(null);
    setFeedback(null);
    try {
      await apiRequest<ClassAdjustmentDto>(`/admin/adjustments/${id}/approve`, {
        method: 'POST',
        body: JSON.stringify({ note: 'Approved by administrator' }),
      });
      setFeedback('Adjustment approved and date-specific override applied.');
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to approve adjustment.');
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Administrator Portal"
      userTitle={user?.loginIdentifier ?? 'ADMIN'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-5">
        <div>
          <h1 className="text-xl font-bold" style={{ color: 'var(--text-primary)' }}>
            Class Adjustments &amp; Substitutions
          </h1>
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            Monitor faculty swaps, substitutions, conflict reports, and approval policies.
          </p>
        </div>
        {dashboard && (
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
            {[
              ['Pending', dashboard.pendingCount, 'var(--status-warning)'],
              ['Accepted', dashboard.acceptedCount, 'var(--status-success)'],
              ['Rejected', dashboard.rejectedCount, 'var(--text-secondary)'],
              ['Conflicted', dashboard.conflictedCount, 'var(--status-error)'],
            ].map(([label, val, color]) => (
              <div key={String(label)} className="bento-card p-4">
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>{label}</p>
                <p className="text-2xl font-bold mt-1" style={{ color: String(color) }}>{val}</p>
              </div>
            ))}
          </div>
        )}

        {dashboard && (
          <div className="bento-card p-4 flex flex-wrap items-center justify-between gap-3">
            <div className="text-xs space-y-0.5">
              <div className="font-semibold flex items-center gap-1.5" style={{ color: 'var(--text-primary)' }}>
                <ShieldCheck className="h-4 w-4" /> Approval Policy: {dashboard.policy.approvalMode}
              </div>
              <p style={{ color: 'var(--text-secondary)' }}>
                Default is Mutual Faculty Approval (`MUTUAL_ONLY`). Switch to `MUTUAL_PLUS_ADMIN` if administrator sign-off is required.
              </p>
            </div>
            <div className="flex gap-2">
              <button type="button" onClick={() => void toggleMode('MUTUAL_ONLY')} className="rounded-xl border px-3 py-1.5 text-xs font-medium" style={{ borderColor: dashboard.policy.approvalMode === 'MUTUAL_ONLY' ? 'var(--brand-primary)' : 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                Mutual Only
              </button>
              <button type="button" onClick={() => void toggleMode('MUTUAL_PLUS_ADMIN')} className="rounded-xl border px-3 py-1.5 text-xs font-medium" style={{ borderColor: dashboard.policy.approvalMode === 'MUTUAL_PLUS_ADMIN' ? 'var(--brand-primary)' : 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                Mutual + Admin
              </button>
            </div>
          </div>
        )}

        {error && <div role="alert" className="bento-card p-3 text-xs" style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}>{error}</div>}
        {feedback && <div className="bento-card p-3 text-xs" style={{ borderColor: 'var(--status-success)', color: 'var(--status-success)' }}>{feedback}</div>}

        <div className="flex flex-wrap items-center justify-between gap-2">
          <select aria-label="Filter adjustment status" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value as AdjustmentStatus | '')} className="rounded-xl border px-3 py-1.5 text-xs" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
            <option value="">All Statuses</option>
            <option value="PENDING">PENDING</option>
            <option value="ACCEPTED">ACCEPTED</option>
            <option value="REJECTED">REJECTED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="EXPIRED">EXPIRED</option>
            <option value="CONFLICTED">CONFLICTED</option>
          </select>
          <button type="button" onClick={() => void loadData()} className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
        </div>

        {loading ? (
          <div className="bento-card p-4 text-xs" style={{ color: 'var(--text-secondary)' }}>Loading adjustment audit log...</div>
        ) : requests.length === 0 ? (
          <div className="bento-card p-6 text-center text-xs" style={{ color: 'var(--text-secondary)' }}>No class adjustments recorded.</div>
        ) : (
          <div className="space-y-3">
            {requests.map((r) => (
              <div key={r.id} className="bento-card p-4 flex flex-wrap items-center justify-between gap-3 text-xs">
                <div className="space-y-1">
                  <div className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                    {r.sourceSubjectCode} · {r.adjustmentType} · <span style={{ color: 'var(--brand-primary)' }}>{r.requestStatus}</span>
                  </div>
                  <p style={{ color: 'var(--text-secondary)' }}>
                    {r.sourceDate} P{r.sourcePeriodNumber} · {r.departmentCode} Sem {r.semesterNumber}-{r.sectionName} · {r.requestingTeacherName} → {r.receivingTeacherName}
                  </p>
                  {r.conflictReason && <p style={{ color: 'var(--status-error)' }}>Conflict: {r.conflictReason}</p>}
                </div>
                {r.requestStatus === 'PENDING' && r.receivingConsented && !r.adminApproved && (
                  <button type="button" onClick={() => void approveRequest(r.id)} className="inline-flex items-center gap-1 rounded-xl px-3 py-1.5 text-xs font-semibold text-white" style={{ backgroundColor: 'var(--brand-primary)' }}>
                    <CheckCircle2 className="h-3.5 w-3.5" /> Admin Approve
                  </button>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </AuthenticatedShell>
  );
}
