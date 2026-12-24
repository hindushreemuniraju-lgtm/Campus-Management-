import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, KeyRound, Shield } from 'lucide-react';
import { apiRequest } from '../../services/apiClient';
import type { AccountStatus, AccountSummaryDto, AuditLogEntry, PageResponse } from '../../types/auth';

export function AdminAccountsPage() {
  const [tab, setTab] = useState<'students' | 'teachers' | 'audit'>('students');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<string>('');
  const [accounts, setAccounts] = useState<AccountSummaryDto[]>([]);
  const [auditLogs, setAuditLogs] = useState<AuditLogEntry[]>([]);
  const [issuedTokenInfo, setIssuedTokenInfo] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    if (tab === 'audit') {
      const page = await apiRequest<PageResponse<AuditLogEntry>>('/admin/audit-logs?page=0&size=25');
      setAuditLogs(page.content);
      return;
    }
    const params = new URLSearchParams({ page: '0', size: '25' });
    if (search.trim()) params.set('search', search.trim());
    if (statusFilter) params.set('status', statusFilter);
    const page = await apiRequest<PageResponse<AccountSummaryDto>>(
      `/admin/accounts/${tab}?${params.toString()}`,
    );
    setAccounts(page.content);
  }, [tab, search, statusFilter]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function toggleStatus(acc: AccountSummaryDto) {
    const next: AccountStatus = acc.accountStatus === 'DISABLED' ? 'ACTIVE' : 'DISABLED';
    await apiRequest(`/admin/accounts/${acc.userId}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status: next }),
    });
    await loadData();
  }

  async function issueToken(acc: AccountSummaryDto) {
    const res = await apiRequest<{ loginIdentifier: string; devActivationToken: string }>(
      `/admin/accounts/${acc.userId}/activation-token`,
      { method: 'POST' },
    );
    setIssuedTokenInfo(`Dev activation token for ${res.loginIdentifier}: ${res.devActivationToken}`);
  }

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
        {(['students', 'teachers', 'audit'] as const).map((t) => (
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
            {t === 'audit' ? 'Audit Logs' : `${t} Accounts`}
          </button>
        ))}
      </div>

      {issuedTokenInfo && (
        <div role="status" className="rounded-xl p-3.5 text-xs font-mono" style={{ backgroundColor: 'var(--status-info-soft)', color: 'var(--status-info)' }}>
          {issuedTokenInfo}
        </div>
      )}

      {tab !== 'audit' ? (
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
      ) : (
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
