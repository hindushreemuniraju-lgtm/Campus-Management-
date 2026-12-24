import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarDays, CheckCircle2, DoorOpen, FileSpreadsheet, FileUp, Plus, RefreshCw } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { StatCard } from '../../components/dashboard/StatCard';
import { PaginationBar } from '../../components/common/PaginationBar';
import { TimetableVersionBadge } from '../../components/timetable/TimetableGrid';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type { TimetableOverviewDto, TimetableSummaryDto } from '../../types/timetable';

export function AdminTimetablePage() {
  const { user } = useAuth();
  const [overview, setOverview] = useState<TimetableOverviewDto | null>(null);
  const [timetables, setTimetables] = useState<TimetableSummaryDto[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '12' });
      if (statusFilter) params.set('status', statusFilter);
      const [ov, list] = await Promise.all([
        apiRequest<TimetableOverviewDto>('/admin/timetables/overview'),
        apiRequest<PageResponse<TimetableSummaryDto>>(`/admin/timetables?${params.toString()}`),
      ]);
      setOverview(ov);
      setTimetables(list.content);
      setTotalPages(list.totalPages);
      setTotalElements(list.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load timetable overview.');
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <AuthenticatedShell
      roleTitle="Timetable Management"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <CalendarDays className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Timetable Overview & Versions
            </h2>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => void load()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
            <Link
              to="/admin/timetable/upload"
              className="inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-2 text-xs font-semibold"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <FileUp className="h-3.5 w-3.5" /> Upload CSV / Excel
            </Link>
            <Link
              to="/admin/timetable/create"
              className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold text-white"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              <Plus className="h-3.5 w-3.5" /> Create Timetable
            </Link>
          </div>
        </div>

        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        {overview && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard label="Published Timetables" value={overview.publishedTimetables} icon={CheckCircle2} />
            <StatCard label="Draft Timetables" value={overview.draftTimetables} icon={FileSpreadsheet} />
            <StatCard label="Active Classrooms" value={overview.configuredClassrooms} icon={DoorOpen} />
            <StatCard label="Published Classes" value={overview.scheduledClasses} icon={CalendarDays} />
          </div>
        )}

        <div className="bento-card p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              Timetable Versions ({totalElements})
            </h3>
            <select
              aria-label="Filter timetable status"
              value={statusFilter}
              onChange={(e) => { setPage(0); setStatusFilter(e.target.value); }}
              className="rounded-xl border px-3 py-1.5 text-xs"
              style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <option value="">All Statuses</option>
              <option value="DRAFT">DRAFT</option>
              <option value="PUBLISHED">PUBLISHED</option>
              <option value="ARCHIVED">ARCHIVED</option>
            </select>
          </div>

          {loading ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading timetables...</p>
          ) : timetables.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              No timetables created yet. Create a draft or upload a CSV/Excel schedule.
            </p>
          ) : (
            <div className="space-y-2">
              {timetables.map((tt) => (
                <div
                  key={tt.id}
                  className="flex flex-wrap items-center justify-between gap-3 rounded-xl border p-3.5 text-sm"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                        {tt.departmentCode} · {tt.academicYearLabel} · Sem {tt.semesterNumber} · Section {tt.sectionName}
                      </span>
                      <TimetableVersionBadge status={tt.status} version={tt.versionNumber} />
                    </div>
                    <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                      Effective {tt.effectiveFrom} to {tt.effectiveTo} · {tt.entryCount} classes · Created by {tt.createdBy}
                    </p>
                  </div>
                  <Link
                    to={`/admin/timetable/${tt.id}`}
                    className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
                    style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                  >
                    {tt.status === 'DRAFT' ? 'Edit & Publish' : 'View & Export'}
                  </Link>
                </div>
              ))}
            </div>
          )}

          <PaginationBar page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
        </div>
      </div>
    </AuthenticatedShell>
  );
}
