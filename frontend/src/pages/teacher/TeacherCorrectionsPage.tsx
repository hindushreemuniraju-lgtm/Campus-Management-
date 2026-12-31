import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, ClipboardCheck, RefreshCw, XCircle } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import {
  AttendanceCorrectionCountdown,
  CorrectionDecisionDialog,
  CorrectionStatusBadge,
} from '../../components/attendance/AttendanceCorrectionCountdown';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type { CorrectionRequestStatus, CorrectionRequestViewDto } from '../../types/correction';

export function TeacherCorrectionsPage() {
  const { user } = useAuth();
  const [requests, setRequests] = useState<CorrectionRequestViewDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<'' | CorrectionRequestStatus>('PENDING');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [dialogState, setDialogState] = useState<{
    request: CorrectionRequestViewDto;
    action: 'approve' | 'reject';
  } | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '15' });
      if (statusFilter) params.set('status', statusFilter);
      const res = await apiRequest<PageResponse<CorrectionRequestViewDto>>(
        `/teacher/attendance/correction-requests?${params.toString()}`,
      );
      setRequests(res.content);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load correction inbox.');
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter]);

  useEffect(() => {
    void load();
  }, [load]);

  const onConfirmDecision = async (reason: string) => {
    if (!dialogState) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      await apiRequest(
        `/teacher/attendance/correction-requests/${dialogState.request.id}/${dialogState.action}`,
        {
          method: 'POST',
          body: JSON.stringify({ reason }),
        },
      );
      setFeedback(
        dialogState.action === 'approve'
          ? `Approved ${dialogState.request.usn}: attendance updated ABSENT → PRESENT.`
          : `Rejected correction request for ${dialogState.request.usn}.`,
      );
      setDialogState(null);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to process decision.');
      setDialogState(null);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Correction Inbox"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <ClipboardCheck className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Attendance Correction Requests ({totalElements})
            </h2>
          </div>

          <div className="flex items-center gap-2">
            <select
              aria-label="Filter inbox status"
              value={statusFilter}
              onChange={(e) => {
                setPage(0);
                setStatusFilter(e.target.value as '' | CorrectionRequestStatus);
              }}
              className="rounded-xl border px-3 py-1.5 text-xs"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <option value="">All Statuses</option>
              <option value="PENDING">PENDING</option>
              <option value="APPROVED">APPROVED</option>
              <option value="REJECTED">REJECTED</option>
              <option value="EXPIRED">EXPIRED</option>
            </select>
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

        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}
        {feedback && <div role="status" className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)' }}>{feedback}</div>}

        {loading ? (
          <div className="bento-card h-36 animate-pulse" />
        ) : error ? null : requests.length === 0 ? (
          <div className="bento-card p-8 text-center text-xs" style={{ color: 'var(--text-secondary)' }}>
            No matching correction requests in your inbox.
          </div>
        ) : (
          <div className="space-y-3">
            {requests.map((req) => {
              const actionable = req.requestStatus === 'PENDING' && !req.locked;
              return (
                <div key={req.id} className="bento-card p-5 space-y-3">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <p className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                        {req.usn} · {req.studentName} · {req.departmentCode} Sem {req.semesterNumber} Sec {req.sectionName}
                      </p>
                      <h3 className="text-base font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>
                        {req.subjectCode} — {req.subjectName} ({req.classDate})
                      </h3>
                    </div>
                    <CorrectionStatusBadge status={req.requestStatus} />
                  </div>

                  <p className="text-xs" style={{ color: 'var(--text-primary)' }}>
                    Student explanation: {req.studentExplanation}
                  </p>
                  <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                    Original: {req.originalStatus} · Current: {req.currentStatus}
                  </p>
                  {req.decisionReason && (
                    <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                      Decision reason: {req.decisionReason}
                    </p>
                  )}

                  <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
                    <AttendanceCorrectionCountdown
                      correctionDeadlineAt={req.correctionDeadlineAt}
                      serverNow={req.serverNow}
                      locked={req.locked}
                    />
                    {actionable && (
                      <div className="flex gap-2">
                        <button
                          type="button"
                          onClick={() => setDialogState({ request: req, action: 'reject' })}
                          className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-semibold"
                          style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}
                        >
                          <XCircle className="h-3.5 w-3.5" /> Reject
                        </button>
                        <button
                          type="button"
                          onClick={() => setDialogState({ request: req, action: 'approve' })}
                          className="inline-flex items-center gap-1 rounded-xl px-3.5 py-1.5 text-xs font-semibold text-white"
                          style={{ backgroundColor: 'var(--brand-primary)' }}
                        >
                          <CheckCircle2 className="h-3.5 w-3.5" /> Approve (ABSENT → PRESENT)
                        </button>
                      </div>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}

        <PaginationBar page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />

        <CorrectionDecisionDialog
          open={dialogState !== null}
          title={
            dialogState?.action === 'approve'
              ? `Approve Correction for ${dialogState.request.usn}`
              : `Reject Correction for ${dialogState?.request.usn ?? ''}`
          }
          confirmLabel={dialogState?.action === 'approve' ? 'Confirm Approval' : 'Confirm Rejection'}
          submitting={submitting}
          onCancel={() => setDialogState(null)}
          onConfirm={(reason) => void onConfirmDecision(reason)}
        />
      </div>
    </AuthenticatedShell>
  );
}
