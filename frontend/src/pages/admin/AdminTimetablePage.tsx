import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Archive,
  CalendarDays,
  CheckCircle2,
  DoorOpen,
  FileSpreadsheet,
  FileUp,
  History,
  Pencil,
  Plus,
  RefreshCw,
  Replace,
  Trash2,
} from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { StatCard } from '../../components/dashboard/StatCard';
import { PaginationBar } from '../../components/common/PaginationBar';
import { ConfirmActionDialog } from '../../components/timetable/ConfirmActionDialog';
import { TimetableVersionBadge } from '../../components/timetable/TimetableGrid';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type { TimetableOverviewDto, TimetableSummaryDto, UploadBatchDto } from '../../types/timetable';

type PendingListAction =
  | { type: 'delete-draft'; target: TimetableSummaryDto }
  | { type: 'archive'; target: TimetableSummaryDto }
  | { type: 'replace'; target: TimetableSummaryDto }
  | { type: 'discard-batch'; target: UploadBatchDto };

export function AdminTimetablePage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [overview, setOverview] = useState<TimetableOverviewDto | null>(null);
  const [timetables, setTimetables] = useState<TimetableSummaryDto[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [pendingAction, setPendingAction] = useState<PendingListAction | null>(null);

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

  const executePendingAction = async ({ note, checked }: { note: string; checked: boolean }) => {
    if (!pendingAction) return;
    setBusy(true);
    setError(null);
    setFeedback(null);
    try {
      if (pendingAction.type === 'delete-draft') {
        await apiRequest(`/admin/timetables/${pendingAction.target.id}`, { method: 'DELETE' });
        setFeedback(`Deleted unused draft v${pendingAction.target.versionNumber} (${pendingAction.target.departmentCode} Sem ${pendingAction.target.semesterNumber} Sec ${pendingAction.target.sectionName}).`);
        setPendingAction(null);
        await load();
      } else if (pendingAction.type === 'archive') {
        await apiRequest(`/admin/timetables/${pendingAction.target.id}/archive`, {
          method: 'POST',
          body: JSON.stringify({ reason: note || undefined }),
        });
        setFeedback(`Archived published timetable v${pendingAction.target.versionNumber}. Historical attendance and records remain preserved.`);
        setPendingAction(null);
        await load();
      } else if (pendingAction.type === 'replace') {
        const draft = await apiRequest<TimetableSummaryDto>(
          `/admin/timetables/${pendingAction.target.id}/create-replacement-draft`,
          {
            method: 'POST',
            body: JSON.stringify({ copyEntries: checked }),
          },
        );
        setPendingAction(null);
        navigate(`/admin/timetable/${draft.id}`);
      } else if (pendingAction.type === 'discard-batch') {
        await apiRequest(`/admin/timetables/upload-batches/${pendingAction.target.id}`, { method: 'DELETE' });
        setFeedback(`Discarded unsuccessful upload batch "${pendingAction.target.originalFilename}".`);
        setPendingAction(null);
        await load();
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Action failed.');
      setPendingAction(null);
    } finally {
      setBusy(false);
    }
  };

  const unsuccessfulBatches = (overview?.recentUploads ?? []).filter(
    (b) => b.batchStatus !== 'CONFIRMED' && !b.timetableVersionId,
  );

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
              Timetable Overview &amp; Versions
            </h2>
          </div>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => void load()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-medium min-h-[44px] sm:min-h-0"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
            <Link
              to="/admin/timetable/upload"
              className="inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <FileUp className="h-3.5 w-3.5" /> Upload &amp; Import
            </Link>
            <Link
              to="/admin/timetable/create"
              className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold text-white min-h-[44px] sm:min-h-0"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              <Plus className="h-3.5 w-3.5" /> Create Timetable
            </Link>
          </div>
        </div>

        {error && (
          <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)', borderColor: 'var(--status-error)' }}>
            {error}
          </div>
        )}
        {feedback && (
          <div role="status" className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)', borderColor: 'var(--status-success)' }}>
            {feedback}
          </div>
        )}

        {overview && (
          <div className="grid grid-cols-2 gap-3 sm:gap-4 lg:grid-cols-5">
            <StatCard label="Published Timetables" value={overview.publishedTimetables} icon={CheckCircle2} />
            <StatCard label="Draft Timetables" value={overview.draftTimetables} icon={FileSpreadsheet} />
            <StatCard label="Archived Versions" value={overview.archivedTimetables ?? 0} icon={Archive} />
            <StatCard label="Active Classrooms" value={overview.configuredClassrooms} icon={DoorOpen} />
            <StatCard label="Published Classes" value={overview.scheduledClasses} icon={CalendarDays} />
          </div>
        )}

        <div className="bento-card p-4 sm:p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              Timetable Versions ({totalElements})
            </h3>
            <select
              aria-label="Filter timetable status"
              value={statusFilter}
              onChange={(e) => { setPage(0); setStatusFilter(e.target.value); }}
              className="rounded-xl border px-3 py-2 text-xs min-h-[44px] sm:min-h-0"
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
              No timetables found for this filter. Create a draft or upload a schedule.
            </p>
          ) : (
            <div className="space-y-2.5">
              {timetables.map((tt) => {
                const canDeleteDraft = tt.status === 'DRAFT' && tt.deletable !== false;
                return (
                  <div
                    key={tt.id}
                    className="flex flex-col lg:flex-row lg:items-center justify-between gap-3 rounded-xl border p-3.5 text-sm"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  >
                    <div className="space-y-1 min-w-0">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                          {tt.departmentCode} · {tt.academicYearLabel} · Sem {tt.semesterNumber} · Section {tt.sectionName}
                        </span>
                        <TimetableVersionBadge status={tt.status} version={tt.versionNumber} />
                      </div>
                      <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                        Effective {tt.effectiveFrom} to {tt.effectiveTo} · {tt.entryCount} classes · Created by {tt.createdBy}
                      </p>
                      {tt.archiveReason && (
                        <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                          Archived{tt.archivedBy ? ` by ${tt.archivedBy}` : ''}: {tt.archiveReason}
                        </p>
                      )}
                      {tt.status === 'DRAFT' && tt.deletable === false && (
                        <p className="text-[11px]" style={{ color: 'var(--status-warning)' }}>
                          Protected: {tt.dependentRecordCount ?? 0} dependent record(s) prevent permanent deletion.
                        </p>
                      )}
                    </div>

                    <div className="flex flex-wrap items-center gap-2 shrink-0">
                      {tt.status === 'DRAFT' && (
                        <>
                          <Link
                            to={`/admin/timetable/${tt.id}`}
                            className="inline-flex items-center gap-1 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                          >
                            <Pencil className="h-3.5 w-3.5" /> Edit Draft
                          </Link>
                          <button
                            type="button"
                            disabled={!canDeleteDraft || busy}
                            title={
                              canDeleteDraft
                                ? 'Permanently delete unused draft'
                                : 'Draft has dependent academic records and cannot be deleted'
                            }
                            onClick={() => setPendingAction({ type: 'delete-draft', target: tt })}
                            className="inline-flex items-center gap-1 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0 disabled:opacity-40"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-error)' }}
                          >
                            <Trash2 className="h-3.5 w-3.5" /> Delete Draft
                          </button>
                        </>
                      )}

                      {tt.status === 'PUBLISHED' && (
                        <>
                          <Link
                            to={`/admin/timetable/${tt.id}`}
                            className="inline-flex items-center gap-1 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                          >
                            <History className="h-3.5 w-3.5" /> View &amp; History
                          </Link>
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => setPendingAction({ type: 'replace', target: tt })}
                            className="inline-flex items-center gap-1 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                          >
                            <Replace className="h-3.5 w-3.5" /> Replace
                          </button>
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => setPendingAction({ type: 'archive', target: tt })}
                            className="inline-flex items-center gap-1 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-warning)' }}
                          >
                            <Archive className="h-3.5 w-3.5" /> Archive
                          </button>
                        </>
                      )}

                      {tt.status === 'ARCHIVED' && (
                        <>
                          <Link
                            to={`/admin/timetable/${tt.id}`}
                            className="inline-flex items-center gap-1 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                          >
                            <History className="h-3.5 w-3.5" /> View Version
                          </Link>
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => setPendingAction({ type: 'replace', target: tt })}
                            className="inline-flex items-center gap-1 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                          >
                            <Plus className="h-3.5 w-3.5" /> New Draft
                          </button>
                        </>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          )}

          <PaginationBar page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
        </div>

        {unsuccessfulBatches.length > 0 && (
          <div className="bento-card p-4 sm:p-5 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Unsuccessful Spreadsheet Upload Batches ({unsuccessfulBatches.length})
              </h3>
              <Link to="/admin/timetable/upload" className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                Manage OCR Imports →
              </Link>
            </div>
            <div className="space-y-2">
              {unsuccessfulBatches.map((b) => (
                <div
                  key={b.id}
                  className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 rounded-xl border p-3 text-xs"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <div>
                    <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                      {b.originalFilename} ({b.batchStatus})
                    </p>
                    <p style={{ color: 'var(--text-secondary)' }}>
                      Valid: {b.validRows} / {b.totalRows} · Invalid: {b.invalidRows} · By {b.uploadedBy}
                      {b.validationSummary ? ` · ${b.validationSummary}` : ''}
                    </p>
                  </div>
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => setPendingAction({ type: 'discard-batch', target: b })}
                    className="inline-flex items-center justify-center gap-1 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0 shrink-0"
                    style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-error)' }}
                  >
                    <Trash2 className="h-3.5 w-3.5" /> Discard Import
                  </button>
                </div>
              ))}
            </div>
          </div>
        )}
      </div>

      <ConfirmActionDialog
        open={pendingAction !== null}
        busy={busy}
        variant={
          pendingAction?.type === 'delete-draft' || pendingAction?.type === 'discard-batch'
            ? 'danger'
            : pendingAction?.type === 'archive'
              ? 'warning'
              : 'primary'
        }
        title={
          pendingAction?.type === 'delete-draft'
            ? `Delete Draft Timetable v${pendingAction.target.versionNumber}?`
            : pendingAction?.type === 'archive'
              ? `Archive Published Timetable v${pendingAction.target.versionNumber}?`
              : pendingAction?.type === 'replace'
                ? `Create Replacement Draft for v${pendingAction.target.versionNumber}?`
                : pendingAction?.type === 'discard-batch'
                  ? 'Discard Unsuccessful Upload Batch?'
                  : ''
        }
        description={
          pendingAction?.type === 'delete-draft'
            ? `This permanently deletes unused draft v${pendingAction.target.versionNumber} (${pendingAction.target.entryCount} draft class entries) and logs the action. Attendance, marks, assignments, and student records are never touched.`
            : pendingAction?.type === 'archive'
              ? 'Archiving removes this timetable from active student and teacher schedules while permanently preserving its version history, classes, attendance records, marks, and audit logs.'
              : pendingAction?.type === 'replace'
                ? 'A new editable DRAFT version will be created linked to this version. The current published timetable stays live until you validate and publish the replacement.'
                : pendingAction?.type === 'discard-batch'
                  ? `This permanently removes the unconfirmed upload batch "${pendingAction.target.originalFilename}" and records an audit log entry.`
                  : ''
        }
        confirmLabel={
          pendingAction?.type === 'delete-draft'
            ? 'Confirm Delete Draft'
            : pendingAction?.type === 'archive'
              ? 'Confirm Archive'
              : pendingAction?.type === 'replace'
                ? 'Create Replacement Draft'
                : 'Confirm Discard'
        }
        noteLabel={pendingAction?.type === 'archive' ? 'Archive reason (optional)' : undefined}
        notePlaceholder="e.g., Mid-semester schedule revision"
        checkboxLabel={pendingAction?.type === 'replace' ? 'Copy existing scheduled classes into the new draft' : undefined}
        defaultCheckboxChecked
        onConfirm={executePendingAction}
        onCancel={() => setPendingAction(null)}
      />
    </AuthenticatedShell>
  );
}
