import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, KeyRound, Mail, RefreshCw, Shield, ShieldAlert, UserPlus } from 'lucide-react';
import { apiRequest } from '../../services/apiClient';
import type {
  AccountStatus,
  AccountSummaryDto,
  AdminAccountDto,
  AdminRosterResponse,
  AuditLogEntry,
  PageResponse,
} from '../../types/auth';

interface ActivationSummary {
  totalAccounts: number;
  activeAccounts: number;
  pendingActivationAccounts: number;
  expiredInvitations: number;
  emailPending: number;
  emailDelivered: number;
  emailFailed: number;
}

interface ActivationRow {
  userId: string;
  loginIdentifier: string;
  accountStatus: AccountStatus;
  role: string;
  tokenExpiresAt: string | null;
  invitationExpired: boolean;
  emailDeliveryStatus: string | null;
  emailLastError: string | null;
}

interface LocalEmailPreview {
  outboxId: string;
  recipientEmail: string;
  subject: string;
  deliveryStatus: string;
  htmlBody: string;
  createdAt: string;
}

export function AdminAccountsPage() {
  const [tab, setTab] = useState<'admins' | 'students' | 'teachers' | 'activations' | 'audit'>('admins');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('');
  const [accounts, setAccounts] = useState<AccountSummaryDto[]>([]);
  const [adminRoster, setAdminRoster] = useState<AdminRosterResponse | null>(null);
  const [newAdminId, setNewAdminId] = useState('');
  const [newAdminEmail, setNewAdminEmail] = useState('');
  const [creatingAdmin, setCreatingAdmin] = useState(false);
  const [auditLogs, setAuditLogs] = useState<AuditLogEntry[]>([]);
  const [issuedTokenInfo, setIssuedTokenInfo] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  // Phase 10.1 Activation & Email Delivery Dashboard
  const [actSummary, setActSummary] = useState<ActivationSummary | null>(null);
  const [actRows, setActRows] = useState<ActivationRow[]>([]);
  const [actFilter, setActFilter] = useState<'ALL' | 'PENDING' | 'EXPIRED' | 'ACTIVE'>('ALL');
  const [selectedUserIds, setSelectedUserIds] = useState<string[]>([]);
  const [emailPreviews, setEmailPreviews] = useState<LocalEmailPreview[] | null>(null);
  const [actFeedback, setActFeedback] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setErrorMsg(null);
    try {
      if (tab === 'admins') {
        const roster = await apiRequest<AdminRosterResponse>('/admin/accounts/admins');
        if (roster && Array.isArray(roster.admins)) {
          setAdminRoster(roster);
        } else {
          setAdminRoster(null);
        }
        return;
      }
      if (tab === 'audit') {
        const page = await apiRequest<PageResponse<AuditLogEntry>>('/admin/audit-logs?page=0&size=25');
        setAuditLogs(page.content);
        return;
      }
      if (tab === 'activations') {
        const params = new URLSearchParams({ status: actFilter });
        if (search.trim()) params.set('search', search.trim());
        const [sum, list] = await Promise.all([
          apiRequest<ActivationSummary>('/admin/accounts/activations/summary'),
          apiRequest<ActivationRow[]>(`/admin/accounts/activations?${params.toString()}`),
        ]);
        setActSummary(sum);
        setActRows(list);
        return;
      }
      const params = new URLSearchParams({ page: '0', size: '25' });
      if (search.trim()) params.set('search', search.trim());
      if (statusFilter) params.set('status', statusFilter);
      const page = await apiRequest<PageResponse<AccountSummaryDto>>(
        `/admin/accounts/${tab}?${params.toString()}`,
      );
      setAccounts(page.content);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to load account records.');
    }
  }, [tab, search, statusFilter, actFilter]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function toggleStatus(acc: AccountSummaryDto) {
    setErrorMsg(null);
    try {
      const next: AccountStatus = acc.accountStatus === 'DISABLED' ? 'ACTIVE' : 'DISABLED';
      await apiRequest(`/admin/accounts/${acc.userId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status: next }),
      });
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to update account status.');
    }
  }

  async function toggleAdminStatus(acc: AdminAccountDto) {
    setErrorMsg(null);
    setActFeedback(null);
    try {
      const next: AccountStatus = acc.accountStatus === 'DISABLED' ? 'ACTIVE' : 'DISABLED';
      await apiRequest(`/admin/accounts/${acc.userId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status: next }),
      });
      setActFeedback(`Updated ${acc.loginIdentifier} status to ${next}.`);
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to update administrator status.');
    }
  }

  async function createSecondaryAdmin(e: FormEvent) {
    e.preventDefault();
    setErrorMsg(null);
    setActFeedback(null);
    setIssuedTokenInfo(null);
    setCreatingAdmin(true);
    try {
      const res = await apiRequest<{
        loginIdentifier: string;
        accountStatus: AccountStatus;
        devActivationToken: string | null;
      }>('/admin/accounts/admins', {
        method: 'POST',
        body: JSON.stringify({
          identifier: newAdminId.trim(),
          email: newAdminEmail.trim() || null,
        }),
      });
      setNewAdminId('');
      setNewAdminEmail('');
      setActFeedback(`Secondary administrator ${res.loginIdentifier} created in ${res.accountStatus} state.`);
      if (res.devActivationToken) {
        setIssuedTokenInfo(`Dev activation token for ${res.loginIdentifier}: ${res.devActivationToken}`);
      }
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to create secondary administrator.');
    } finally {
      setCreatingAdmin(false);
    }
  }

  async function issueAdminRecovery(acc: AdminAccountDto) {
    setErrorMsg(null);
    setActFeedback(null);
    setIssuedTokenInfo(null);
    try {
      const res = await apiRequest<{
        loginIdentifier: string;
        recoveryType: string;
        devToken: string | null;
      }>(`/admin/accounts/admins/${acc.userId}/recovery`, { method: 'POST' });
      setActFeedback(`${res.recoveryType.replace('_', ' ')} issued for ${res.loginIdentifier}.`);
      if (res.devToken) {
        setIssuedTokenInfo(`Dev recovery token for ${res.loginIdentifier}: ${res.devToken}`);
      }
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to issue administrator recovery.');
    }
  }

  async function issueToken(acc: AccountSummaryDto) {
    setErrorMsg(null);
    try {
      const res = await apiRequest<{ loginIdentifier: string; devActivationToken: string | null }>(
        `/admin/accounts/${acc.userId}/activation-token`,
        { method: 'POST' },
      );
      if (res.devActivationToken) {
        setIssuedTokenInfo(`Dev activation token for ${res.loginIdentifier}: ${res.devActivationToken}`);
      } else {
        setActFeedback(`Activation invitation queued for ${res.loginIdentifier}.`);
      }
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to issue activation token.');
    }
  }

  async function resendOne(userId: string) {
    setErrorMsg(null);
    setActFeedback(null);
    try {
      await apiRequest(`/admin/accounts/activations/${userId}/resend`, { method: 'POST' });
      setActFeedback('Activation invitation queued for delivery.');
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to resend invitation.');
    }
  }

  async function bulkResend() {
    if (selectedUserIds.length === 0) return;
    setErrorMsg(null);
    setActFeedback(null);
    try {
      const res = await apiRequest<{ requested: number; resent: number; skipped: number }>(
        '/admin/accounts/activations/bulk-resend',
        { method: 'POST', body: JSON.stringify({ userIds: selectedUserIds }) },
      );
      setSelectedUserIds([]);
      setActFeedback(`Bulk resend complete: ${res.resent} queued, ${res.skipped} skipped.`);
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Bulk resend failed.');
    }
  }

  async function retryFailed() {
    setErrorMsg(null);
    setActFeedback(null);
    try {
      const res = await apiRequest<{ requeuedCount: number }>(
        '/admin/accounts/activations/retry-failed',
        { method: 'POST' },
      );
      setActFeedback(`Re-queued ${res.requeuedCount} failed invitation(s) for retry.`);
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to requeue failed deliveries.');
    }
  }

  async function openEmailPreview() {
    setErrorMsg(null);
    try {
      const list = await apiRequest<LocalEmailPreview[]>('/admin/accounts/activations/email-preview');
      setEmailPreviews(list);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Local email preview is unavailable in this environment.');
    }
  }

  const adminList = Array.isArray(adminRoster?.admins) ? adminRoster.admins : [];
  const activePrimaryCount = adminList.filter((a) => a.primaryAdmin && a.accountStatus === 'ACTIVE').length;

  return (
    <div className="mx-auto max-w-6xl px-4 py-8 space-y-6">
      <div>
        <Link to="/admin/dashboard" className="inline-flex items-center gap-1.5 text-xs font-semibold hover:underline" style={{ color: 'var(--brand-primary)' }}>
          <ArrowLeft className="h-3.5 w-3.5" /> Back to Admin Portal
        </Link>
        <h1 className="mt-1 text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
          Account Management &amp; Audit Logs
        </h1>
      </div>

      <div className="flex flex-wrap gap-2">
        {(['admins', 'students', 'teachers', 'activations', 'audit'] as const).map((t) => (
          <button
            key={t}
            type="button"
            onClick={() => setTab(t)}
            className="rounded-xl px-4 py-2 text-xs font-semibold border capitalize"
            style={{
              backgroundColor: tab === t ? 'var(--brand-soft)' : 'var(--bg-card)',
              borderColor: tab === t ? 'var(--brand-primary)' : 'var(--border-subtle)',
              color: tab === t ? 'var(--brand-primary)' : 'var(--text-primary)',
            }}
          >
            {t === 'admins'
              ? 'Administrators (Max 2)'
              : t === 'audit'
                ? 'Audit Logs'
                : t === 'activations'
                  ? 'Activations & Email Delivery'
                  : `${t} Accounts`}
          </button>
        ))}
      </div>

      {errorMsg && (
        <div role="alert" className="rounded-xl p-3.5 text-xs font-semibold" style={{ backgroundColor: 'var(--status-error-soft)', color: 'var(--status-error)' }}>
          {errorMsg}
        </div>
      )}

      {issuedTokenInfo && (
        <div role="status" className="rounded-xl p-3.5 text-xs font-mono" style={{ backgroundColor: 'var(--status-info-soft)', color: 'var(--status-info)' }}>
          {issuedTokenInfo}
        </div>
      )}

      {actFeedback && (
        <div role="status" className="rounded-xl p-3.5 text-xs font-semibold" style={{ backgroundColor: 'var(--status-success-soft)', color: 'var(--status-success)' }}>
          {actFeedback}
        </div>
      )}

      {tab === 'admins' && adminRoster && (
        <div className="space-y-4">
          <div className="bento-card p-5 flex flex-wrap items-center justify-between gap-4">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <ShieldAlert className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
                <h2 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Administrator Governance ({adminRoster.currentCount} / {adminRoster.maxAdmins})
                </h2>
              </div>
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                SmartCampus enforces a strict limit of 2 administrator accounts: 1 Primary Administrator and at most 1 Secondary Administrator.
                {!adminRoster.callerIsPrimaryAdmin && ' You are signed in as a Secondary Administrator (read-only view).'}
              </p>
            </div>
            <span className="rounded-full px-3 py-1 text-xs font-semibold" style={{ backgroundColor: 'var(--brand-soft)', color: 'var(--brand-primary)' }}>
              {adminRoster.callerIsPrimaryAdmin ? 'Primary Admin Access' : 'Read-Only View'}
            </span>
          </div>

          <div className="bento-card overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                <tr>
                  <th className="p-3">Identifier</th>
                  <th className="p-3">Role</th>
                  <th className="p-3">Email</th>
                  <th className="p-3">Status</th>
                  <th className="p-3">Last Login</th>
                  <th className="p-3">Actions</th>
                </tr>
              </thead>
              <tbody>
                {adminList.map((acc) => {
                  const isProtectedPrimary = acc.primaryAdmin && acc.accountStatus === 'ACTIVE' && activePrimaryCount <= 1;
                  return (
                    <tr key={acc.userId} className="border-b last:border-b-0" style={{ borderColor: 'var(--border-subtle)' }}>
                      <td className="p-3 font-mono font-semibold">{acc.loginIdentifier}</td>
                      <td className="p-3">
                        <span
                          className="rounded-full px-2.5 py-0.5 text-[11px] font-semibold"
                          style={{
                            backgroundColor: acc.primaryAdmin ? 'var(--brand-soft)' : 'var(--bg-main)',
                            color: acc.primaryAdmin ? 'var(--brand-primary)' : 'var(--text-secondary)',
                          }}
                        >
                          {acc.primaryAdmin ? 'PRIMARY_ADMIN' : 'ADMIN (Secondary)'}
                        </span>
                      </td>
                      <td className="p-3">{acc.email ?? '—'}</td>
                      <td className="p-3">
                        {acc.accountStatus}
                        {acc.mustChangePassword && (
                          <span className="ml-1.5 text-[10px]" style={{ color: 'var(--status-warning)' }}>
                            (Password change required)
                          </span>
                        )}
                      </td>
                      <td className="p-3">{acc.lastLoginAt ? new Date(acc.lastLoginAt).toLocaleString() : 'Never'}</td>
                      <td className="p-3 flex flex-wrap gap-2">
                        {adminRoster.callerIsPrimaryAdmin ? (
                          <>
                            <button
                              type="button"
                              disabled={acc.accountStatus === 'DISABLED'}
                              onClick={() => void issueAdminRecovery(acc)}
                              className="inline-flex items-center gap-1 rounded-lg px-2.5 py-1 border disabled:opacity-40"
                            >
                              <KeyRound className="h-3 w-3" /> {acc.accountStatus === 'PENDING_ACTIVATION' ? 'Resend Activation' : 'Recovery'}
                            </button>
                            <button
                              type="button"
                              disabled={isProtectedPrimary}
                              title={isProtectedPrimary ? 'The last active Primary Administrator cannot be disabled.' : undefined}
                              onClick={() => void toggleAdminStatus(acc)}
                              className="inline-flex items-center gap-1 rounded-lg px-2.5 py-1 border disabled:opacity-40"
                            >
                              <Shield className="h-3 w-3" /> {acc.accountStatus === 'DISABLED' ? 'Enable' : 'Disable'}
                            </button>
                          </>
                        ) : (
                          <span style={{ color: 'var(--text-secondary)' }}>Primary Admin only</span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {adminRoster.callerIsPrimaryAdmin && (
            <form onSubmit={(e) => void createSecondaryAdmin(e)} className="bento-card p-5 space-y-4">
              <div className="flex items-center gap-2">
                <UserPlus className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Add Secondary Administrator
                </h3>
              </div>
              {adminRoster.currentCount >= adminRoster.maxAdmins ? (
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                  Maximum administrator limit reached ({adminRoster.currentCount} / {adminRoster.maxAdmins}). No additional administrator accounts can be created.
                </p>
              ) : (
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 items-end">
                  <label className="text-xs space-y-1">
                    <span className="font-medium" style={{ color: 'var(--text-secondary)' }}>Administrator ID</span>
                    <input
                      required
                      value={newAdminId}
                      onChange={(e) => setNewAdminId(e.target.value)}
                      placeholder="e.g. ADMIN02"
                      className="w-full rounded-xl px-3 py-2 text-xs border"
                      style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    />
                  </label>
                  <label className="text-xs space-y-1">
                    <span className="font-medium" style={{ color: 'var(--text-secondary)' }}>Official Email (optional)</span>
                    <input
                      type="email"
                      value={newAdminEmail}
                      onChange={(e) => setNewAdminEmail(e.target.value)}
                      placeholder="office@college.edu"
                      className="w-full rounded-xl px-3 py-2 text-xs border"
                      style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    />
                  </label>
                  <button
                    type="submit"
                    disabled={creatingAdmin}
                    className="rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-50"
                    style={{ backgroundColor: 'var(--brand-primary)' }}
                  >
                    {creatingAdmin ? 'Creating...' : 'Create Secondary Admin'}
                  </button>
                </div>
              )}
            </form>
          )}
        </div>
      )}

      {tab === 'activations' && (
        <div className="space-y-4">
          {actSummary && (
            <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-7 gap-3">
              {[
                { label: 'Total Accounts', value: actSummary.totalAccounts },
                { label: 'Active', value: actSummary.activeAccounts },
                { label: 'Pending', value: actSummary.pendingActivationAccounts },
                { label: 'Expired Invites', value: actSummary.expiredInvitations },
                { label: 'Email Queued', value: actSummary.emailPending },
                { label: 'Email Delivered', value: actSummary.emailDelivered },
                { label: 'Email Failed', value: actSummary.emailFailed },
              ].map((kpi) => (
                <div key={kpi.label} className="bento-card p-3.5">
                  <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>{kpi.label}</p>
                  <p className="text-xl font-bold" style={{ color: 'var(--text-primary)' }}>{kpi.value}</p>
                </div>
              ))}
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap gap-2">
              <input
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search USN or Faculty ID..."
                className="rounded-xl px-3 py-1.5 text-xs border"
                style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              />
              <select
                value={actFilter}
                onChange={(e) => setActFilter(e.target.value as typeof actFilter)}
                aria-label="Filter activations"
                className="rounded-xl px-3 py-1.5 text-xs border"
                style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <option value="ALL">All Accounts</option>
                <option value="PENDING">Pending Activation</option>
                <option value="EXPIRED">Expired Invitations</option>
                <option value="ACTIVE">Active Accounts</option>
              </select>
            </div>
            <div className="flex flex-wrap gap-2 text-xs">
              <button
                type="button"
                disabled={selectedUserIds.length === 0}
                onClick={() => void bulkResend()}
                className="rounded-xl px-3 py-1.5 font-semibold text-white disabled:opacity-40"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                Bulk Resend ({selectedUserIds.length})
              </button>
              <button
                type="button"
                onClick={() => void retryFailed()}
                className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 font-semibold"
                style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <RefreshCw className="h-3.5 w-3.5" /> Retry Failed Deliveries
              </button>
              <button
                type="button"
                onClick={() => void openEmailPreview()}
                className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 font-semibold"
                style={{ borderColor: 'var(--brand-primary)', color: 'var(--brand-primary)' }}
              >
                <Mail className="h-3.5 w-3.5" /> Local Email Preview
              </button>
            </div>
          </div>

          {emailPreviews && (
            <div className="bento-card p-4 space-y-3">
              <div className="flex items-center justify-between">
                <h2 className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Admin-Only Local Activation Email Preview ({emailPreviews.length})
                </h2>
                <button type="button" onClick={() => setEmailPreviews(null)} className="text-xs underline">
                  Close Preview
                </button>
              </div>
              <div className="space-y-2 max-h-72 overflow-y-auto text-xs">
                {emailPreviews.map((p) => (
                  <div key={p.outboxId} className="rounded-lg border p-3 space-y-1" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                    <div className="flex flex-wrap justify-between gap-2 font-semibold">
                      <span>To: {p.recipientEmail} · {p.subject}</span>
                      <span>{p.deliveryStatus}</span>
                    </div>
                    <div className="text-[11px] opacity-90" dangerouslySetInnerHTML={{ __html: p.htmlBody }} />
                  </div>
                ))}
              </div>
            </div>
          )}

          <div className="bento-card overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                <tr>
                  <th className="p-3">Select</th>
                  <th className="p-3">Identifier</th>
                  <th className="p-3">Role / Status</th>
                  <th className="p-3">Token Expiry</th>
                  <th className="p-3">Email Delivery</th>
                  <th className="p-3">Action</th>
                </tr>
              </thead>
              <tbody>
                {actRows.map((row) => (
                  <tr key={row.userId} className="border-b last:border-b-0" style={{ borderColor: 'var(--border-subtle)' }}>
                    <td className="p-3">
                      <input
                        type="checkbox"
                        disabled={row.accountStatus !== 'PENDING_ACTIVATION'}
                        checked={selectedUserIds.includes(row.userId)}
                        onChange={() =>
                          setSelectedUserIds((prev) =>
                            prev.includes(row.userId) ? prev.filter((id) => id !== row.userId) : [...prev, row.userId],
                          )
                        }
                      />
                    </td>
                    <td className="p-3 font-mono font-semibold">{row.loginIdentifier}</td>
                    <td className="p-3">
                      {row.role} · {row.accountStatus}
                      {row.invitationExpired && <span className="ml-1.5 text-[10px]" style={{ color: 'var(--status-error)' }}>(EXPIRED)</span>}
                    </td>
                    <td className="p-3">{row.tokenExpiresAt ? new Date(row.tokenExpiresAt).toLocaleString() : '—'}</td>
                    <td className="p-3">
                      {row.emailDeliveryStatus ?? 'NOT_QUEUED'}
                      {row.emailLastError && <div className="text-[10px]" style={{ color: 'var(--status-error)' }}>{row.emailLastError}</div>}
                    </td>
                    <td className="p-3">
                      {row.accountStatus === 'PENDING_ACTIVATION' && (
                        <button
                          type="button"
                          onClick={() => void resendOne(row.userId)}
                          className="rounded-lg border px-2.5 py-1 font-medium"
                          style={{ borderColor: 'var(--brand-primary)', color: 'var(--brand-primary)' }}
                        >
                          Resend Invitation
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {(tab === 'students' || tab === 'teachers') && (
        <div className="space-y-4">
          <div className="flex flex-wrap gap-3">
            <input
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search by USN or Faculty ID..."
              className="rounded-xl px-3.5 py-2 text-sm border w-full sm:w-64"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              aria-label="Filter by account status"
              className="rounded-xl px-3.5 py-2 text-sm border"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <option value="">All Statuses</option>
              <option value="PENDING_ACTIVATION">Pending Activation</option>
              <option value="ACTIVE">Active</option>
              <option value="DISABLED">Disabled</option>
            </select>
          </div>

          <div className="bento-card overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                <tr>
                  <th className="p-3">Identifier</th>
                  <th className="p-3">Status</th>
                  <th className="p-3">Password Setup</th>
                  <th className="p-3">Actions</th>
                </tr>
              </thead>
              <tbody>
                {accounts.map((acc) => (
                  <tr key={acc.userId} className="border-b last:border-b-0" style={{ borderColor: 'var(--border-subtle)' }}>
                    <td className="p-3 font-mono font-semibold">{acc.loginIdentifier}</td>
                    <td className="p-3">{acc.accountStatus}</td>
                    <td className="p-3">{acc.mustChangePassword ? 'Pending' : 'Completed'}</td>
                    <td className="p-3 flex flex-wrap gap-2">
                      <button
                        type="button"
                        onClick={() => void issueToken(acc)}
                        className="inline-flex items-center gap-1 rounded-lg px-2.5 py-1 border"
                      >
                        <KeyRound className="h-3 w-3" /> Issue Activation
                      </button>
                      <button
                        type="button"
                        onClick={() => void toggleStatus(acc)}
                        className="inline-flex items-center gap-1 rounded-lg px-2.5 py-1 border"
                      >
                        <Shield className="h-3 w-3" /> {acc.accountStatus === 'DISABLED' ? 'Enable' : 'Disable'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {tab === 'audit' && (
        <div className="bento-card overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
              <tr>
                <th className="p-3">Actor</th>
                <th className="p-3">Event</th>
                <th className="p-3">Outcome</th>
                <th className="p-3">Details</th>
              </tr>
            </thead>
            <tbody>
              {auditLogs.map((log) => (
                <tr key={log.id} className="border-b last:border-b-0" style={{ borderColor: 'var(--border-subtle)' }}>
                  <td className="p-3 font-mono">{log.actorIdentifier ?? '-'}</td>
                  <td className="p-3">{log.eventType}</td>
                  <td className="p-3">{log.outcome}</td>
                  <td className="p-3">{log.details}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
