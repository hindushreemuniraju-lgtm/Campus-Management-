import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { MessageSquarePlus, RefreshCw } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { STUDENT_NAV_ITEMS } from '../../components/layout/roleNavItems';
import {
  AttendanceCorrectionCountdown,
  CorrectionStatusBadge,
} from '../../components/attendance/AttendanceCorrectionCountdown';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type { StudentAttendanceRecordDto } from '../../types/attendance';
import type { CorrectionRequestStatus, CorrectionRequestViewDto } from '../../types/correction';

export function StudentCorrectionsPage() {
  const { user } = useAuth();
  const [requests, setRequests] = useState<CorrectionRequestViewDto[]>([]);
  const [absentRecords, setAbsentRecords] = useState<StudentAttendanceRecordDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<'' | CorrectionRequestStatus>('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [selectedRecordId, setSelectedRecordId] = useState('');
  const [explanation, setExplanation] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '10' });
      if (statusFilter) params.set('status', statusFilter);

      const [reqPage, histPage] = await Promise.all([
        apiRequest<PageResponse<CorrectionRequestViewDto>>(`/student/attendance/correction-requests?${params.toString()}`),
        apiRequest<PageResponse<StudentAttendanceRecordDto>>('/student/attendance/history?status=ABSENT&page=0&size=20'),
      ]);
      setRequests(reqPage.content);
      setTotalPages(reqPage.totalPages);
      setTotalElements(reqPage.totalElements);
      setAbsentRecords(histPage.content);
      setSelectedRecordId((prev) => prev || (histPage.content[0]?.recordId ?? ''));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load correction requests.');
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter]);

  useEffect(() => {
    void load();
  }, [load]);

  const onSubmitRequest = async (e: FormEvent) => {
    e.preventDefault();
    if (!selectedRecordId || !explanation.trim()) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      await apiRequest('/student/attendance/correction-requests', {
        method: 'POST',
        body: JSON.stringify({
          attendanceRecordId: selectedRecordId,
          explanation: explanation.trim(),
        }),
      });
      setExplanation('');
      setFeedback('Correction request submitted to the responsible lecturer.');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to submit correction request.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Attendance Corrections"
      userTitle={user?.loginIdentifier ?? 'Student'}
      navItems={STUDENT_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <MessageSquarePlus className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Attendance Correction Requests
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

        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}
        {feedback && <div role="status" className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)' }}>{feedback}</div>}

        <form onSubmit={(e) => void onSubmitRequest(e)} className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Request Correction for an Absent Class (Within 24 Hours)
          </h3>
          {absentRecords.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              You have no ABSENT attendance records eligible for correction.
            </p>
          ) : (
            <>
              <div className="space-y-1">
                <label htmlFor="corr-record" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  Absent Attendance Record
                </label>
                <select
                  id="corr-record"
                  value={selectedRecordId}
                  onChange={(e) => setSelectedRecordId(e.target.value)}
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  {absentRecords.map((rec) => (
                    <option key={rec.recordId} value={rec.recordId}>
                      {rec.classDate} · {rec.subjectCode} ({rec.subjectName}) · {rec.lecturerName}
                    </option>
                  ))}
                </select>
              </div>
              <div className="space-y-1">
                <label htmlFor="corr-explanation" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  Explanation (required, max 500 characters)
                </label>
                <textarea
                  id="corr-explanation"
                  required
                  maxLength={500}
                  rows={2}
                  value={explanation}
                  onChange={(e) => setExplanation(e.target.value)}
                  placeholder="Explain why you were present during this lecture..."
                  className="w-full rounded-xl border p-3 text-sm"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
              </div>
              <button
                type="submit"
                disabled={submitting || !selectedRecordId || !explanation.trim()}
                className="rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                {submitting ? 'Submitting...' : 'Submit Correction Request'}
              </button>
            </>
          )}
        </form>

        <div className="bento-card p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              My Requests ({totalElements})
            </h3>
            <select
              aria-label="Filter correction status"
              value={statusFilter}
              onChange={(e) => {
                setPage(0);
                setStatusFilter(e.target.value as '' | CorrectionRequestStatus);
              }}
              className="rounded-xl border px-3 py-1.5 text-xs"
              style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <option value="">All Statuses</option>
              <option value="PENDING">PENDING</option>
              <option value="APPROVED">APPROVED</option>
              <option value="REJECTED">REJECTED</option>
              <option value="EXPIRED">EXPIRED</option>
            </select>
          </div>

          {loading ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading requests...</p>
          ) : requests.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No correction requests submitted yet.</p>
          ) : (
            <div className="space-y-3">
              {requests.map((req) => (
                <div key={req.id} className="rounded-xl border p-4 space-y-2 text-sm" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                      {req.subjectCode} — {req.subjectName} ({req.classDate})
                    </span>
                    <CorrectionStatusBadge status={req.requestStatus} />
                  </div>
                  <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                    Lecturer: {req.lecturerName} · Original: {req.originalStatus} → Current: {req.currentStatus}
                  </p>
                  <p className="text-xs" style={{ color: 'var(--text-primary)' }}>
                    Your note: {req.studentExplanation}
                  </p>
                  {req.decisionReason && (
                    <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                      Lecturer decision: {req.decisionReason}
                    </p>
                  )}
                  <AttendanceCorrectionCountdown
                    correctionDeadlineAt={req.correctionDeadlineAt}
                    serverNow={req.serverNow}
                    locked={req.locked}
                  />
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
