import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { ArrowLeftRight, CheckCircle2, Clock, RefreshCw, XCircle } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type {
  AdjustmentType,
  ClassAdjustmentDto,
  ScheduleSlotDto,
  TeacherOptionDto,
  TeacherTimetableResponse,
} from '../../types/timetable';

export function TeacherAdjustmentsPage() {
  const { user } = useAuth();
  const [tab, setTab] = useState<'request' | 'incoming' | 'outgoing' | 'history'>('incoming');
  const [incoming, setIncoming] = useState<ClassAdjustmentDto[]>([]);
  const [outgoing, setOutgoing] = useState<ClassAdjustmentDto[]>([]);
  const [slots, setSlots] = useState<ScheduleSlotDto[]>([]);
  const [teachers, setTeachers] = useState<TeacherOptionDto[]>([]);

  const [adjType, setAdjType] = useState<AdjustmentType>('TEMPORARY_SUBSTITUTE');
  const [sourceEntryId, setSourceEntryId] = useState('');
  const [sourceDate, setSourceDate] = useState('');
  const [receivingTeacherId, setReceivingTeacherId] = useState('');
  const [reason, setReason] = useState('');
  const [spanPeriods, setSpanPeriods] = useState(1);

  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [inc, out, tt, tr] = await Promise.all([
        apiRequest<ClassAdjustmentDto[]>('/teacher/adjustments/incoming'),
        apiRequest<ClassAdjustmentDto[]>('/teacher/adjustments/outgoing'),
        apiRequest<TeacherTimetableResponse>('/teacher/timetable'),
        apiRequest<TeacherOptionDto[]>('/teacher/adjustments/teachers'),
      ]);
      setIncoming(inc);
      setOutgoing(out);
      setSlots(tt.slots);
      setTeachers(tr);
      if (tt.slots.length > 0 && !sourceEntryId) setSourceEntryId(tt.slots[0].timetableEntryId);
      if (!sourceDate) setSourceDate(tt.today);
      if (tr.length > 0 && !receivingTeacherId) setReceivingTeacherId(tr[0].id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load class adjustments.');
    } finally {
      setLoading(false);
    }
  }, [sourceEntryId, sourceDate, receivingTeacherId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const submitRequest = async (e: FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      await apiRequest<ClassAdjustmentDto>('/teacher/adjustments', {
        method: 'POST',
        body: JSON.stringify({
          adjustmentType: adjType,
          sourceEntryId,
          sourceDate,
          receivingTeacherId,
          spanPeriods,
          reason,
        }),
      });
      setReason('');
      setFeedback('Class adjustment request submitted. Awaiting receiving lecturer consent.');
      setTab('outgoing');
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to submit adjustment request.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDecision = async (id: string, action: 'accept' | 'reject' | 'withdraw') => {
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      await apiRequest<ClassAdjustmentDto>(`/teacher/adjustments/${id}/${action}`, {
        method: 'POST',
        body: action === 'withdraw' ? undefined : JSON.stringify({ note: `${action}ed via lecturer portal` }),
      });
      setFeedback(`Request ${action}ed successfully.`);
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : `Failed to ${action} request.`);
    } finally {
      setSubmitting(false);
    }
  };

  const selectedSlot = slots.find((s) => s.timetableEntryId === sourceEntryId);
  const selectedTeacher = teachers.find((t) => t.id === receivingTeacherId);
  const historyList = [...incoming, ...outgoing].filter((r) => r.requestStatus !== 'PENDING');

  return (
    <AuthenticatedShell
      roleTitle="Lecturer Portal"
      userTitle={user?.loginIdentifier ?? 'TEACHER'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-4">
        <div>
          <h1 className="text-xl font-bold" style={{ color: 'var(--text-primary)' }}>
            Class Swapping &amp; Substitutions
          </h1>
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            Exchange periods, assign substitute coverage, and review mutual-approval requests.
          </p>
        </div>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap gap-2">
            {([
              ['incoming', `Incoming (${incoming.filter((r) => r.requestStatus === 'PENDING').length})`],
              ['outgoing', `Outgoing (${outgoing.filter((r) => r.requestStatus === 'PENDING').length})`],
              ['request', 'Request Adjustment'],
              ['history', `History (${historyList.length})`],
            ] as const).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setTab(key)}
                className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
                style={{
                  borderColor: tab === key ? 'var(--brand-primary)' : 'var(--border-subtle)',
                  backgroundColor: tab === key ? 'var(--brand-soft)' : 'var(--bg-card)',
                  color: 'var(--text-primary)',
                }}
              >
                {label}
              </button>
            ))}
          </div>
          <button
            type="button"
            onClick={() => void loadData()}
            className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
        </div>

        {error && (
          <div role="alert" className="bento-card p-3 text-xs" style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}>
            {error}
          </div>
        )}
        {feedback && (
          <div className="bento-card p-3 text-xs" style={{ borderColor: 'var(--status-success)', color: 'var(--status-success)' }}>
            {feedback}
          </div>
        )}

        {loading && <div className="bento-card p-4 text-xs" style={{ color: 'var(--text-secondary)' }}>Loading adjustment data...</div>}

        {!loading && tab === 'request' && (
          <form onSubmit={(e) => void submitRequest(e)} className="bento-card p-5 space-y-4">
            <h3 className="text-sm font-semibold flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
              <ArrowLeftRight className="h-4 w-4" /> New Class Adjustment Request
            </h3>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 text-xs">
              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Adjustment Type</span>
                <select value={adjType} onChange={(e) => setAdjType(e.target.value as AdjustmentType)} className="w-full rounded-xl border px-3 py-2 text-sm" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                  <option value="TEMPORARY_SUBSTITUTE">Temporary Substitute Faculty</option>
                  <option value="PERIOD_EXCHANGE">Period Exchange</option>
                  <option value="SUBJECT_REPLACEMENT">Temporary Subject Replacement</option>
                  <option value="RESCHEDULE">Reschedule Class</option>
                  <option value="LAB_EXCHANGE">Laboratory Session Exchange</option>
                </select>
              </label>
              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Your Scheduled Session</span>
                <select value={sourceEntryId} onChange={(e) => setSourceEntryId(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                  {slots.map((s) => (
                    <option key={s.timetableEntryId} value={s.timetableEntryId}>
                      {s.dayOfWeek} P{s.periodNumber} · {s.subjectCode} ({s.departmentCode} Sem {s.semesterNumber}-{s.sectionName})
                    </option>
                  ))}
                </select>
              </label>
              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Class Date</span>
                <input type="date" value={sourceDate} onChange={(e) => setSourceDate(e.target.value)} required className="w-full rounded-xl border px-3 py-2 text-sm" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
              </label>
              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Covering / Receiving Lecturer</span>
                <select value={receivingTeacherId} onChange={(e) => setReceivingTeacherId(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                  {teachers.map((t) => (
                    <option key={t.id} value={t.id}>{t.facultyId} — {t.fullName} ({t.departmentCode})</option>
                  ))}
                </select>
              </label>
              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Period Span</span>
                <input type="number" min={1} max={4} value={spanPeriods} onChange={(e) => setSpanPeriods(Number(e.target.value))} className="w-full rounded-xl border px-3 py-2 text-sm" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
              </label>
              <label className="space-y-1 sm:col-span-2 lg:col-span-3">
                <span style={{ color: 'var(--text-secondary)' }}>Reason for Adjustment</span>
                <input value={reason} onChange={(e) => setReason(e.target.value)} required placeholder="e.g., Attending academic workshop / lab evaluation" className="w-full rounded-xl border px-3 py-2 text-sm" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
              </label>
            </div>

            {selectedSlot && selectedTeacher && (
              <div className="rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)', color: 'var(--text-secondary)' }}>
                <strong>Preview:</strong> {selectedSlot.subjectCode} on <strong>{sourceDate}</strong> (P{selectedSlot.periodNumber}) will be adjusted via <strong>{adjType}</strong> with <strong>{selectedTeacher.fullName}</strong>. Pending requests never alter the published schedule until accepted.
              </div>
            )}

            <button type="submit" disabled={submitting || !sourceEntryId || !receivingTeacherId} className="rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-50" style={{ backgroundColor: 'var(--brand-primary)' }}>
              {submitting ? 'Submitting...' : 'Submit Adjustment Request'}
            </button>
          </form>
        )}

        {!loading && tab !== 'request' && (
          <div className="space-y-3">
            {(tab === 'incoming' ? incoming : tab === 'outgoing' ? outgoing : historyList).length === 0 ? (
              <div className="bento-card p-6 text-center text-xs" style={{ color: 'var(--text-secondary)' }}>
                No {tab} class adjustment requests found.
              </div>
            ) : (
              (tab === 'incoming' ? incoming : tab === 'outgoing' ? outgoing : historyList).map((r) => (
                <div key={r.id} className="bento-card p-4 flex flex-wrap items-center justify-between gap-3">
                  <div className="space-y-1 text-xs">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-bold text-sm" style={{ color: 'var(--text-primary)' }}>
                        {r.sourceSubjectCode} · {r.adjustmentType.replace(/_/g, ' ')}
                      </span>
                      <span className="rounded-full border px-2 py-0.5 text-[10px] font-semibold" style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}>
                        {r.requestStatus}
                      </span>
                    </div>
                    <p style={{ color: 'var(--text-secondary)' }}>
                      Date: <strong>{r.sourceDate}</strong> (P{r.sourcePeriodNumber}, {r.sourceStartTime.slice(0, 5)}–{r.sourceEndTime.slice(0, 5)}) · {r.departmentCode} Sem {r.semesterNumber}-{r.sectionName}
                    </p>
                    <p style={{ color: 'var(--text-secondary)' }}>
                      Requester: {r.requestingTeacherName} → Covering: {r.receivingTeacherName} · Reason: {r.reason}
                    </p>
                    {r.conflictReason && <p style={{ color: 'var(--status-error)' }}>Conflict: {r.conflictReason}</p>}
                  </div>
                  <div className="flex flex-wrap gap-2">
                    {tab === 'incoming' && r.requestStatus === 'PENDING' && (
                      <>
                        <button type="button" disabled={submitting} onClick={() => void handleDecision(r.id, 'accept')} className="inline-flex items-center gap-1 rounded-xl px-3 py-1.5 text-xs font-semibold text-white" style={{ backgroundColor: 'var(--status-success)' }}>
                          <CheckCircle2 className="h-3.5 w-3.5" /> Accept
                        </button>
                        <button type="button" disabled={submitting} onClick={() => void handleDecision(r.id, 'reject')} className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-semibold" style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}>
                          <XCircle className="h-3.5 w-3.5" /> Reject
                        </button>
                      </>
                    )}
                    {tab === 'outgoing' && r.requestStatus === 'PENDING' && (
                      <button type="button" disabled={submitting} onClick={() => void handleDecision(r.id, 'withdraw')} className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                        <Clock className="h-3.5 w-3.5" /> Withdraw
                      </button>
                    )}
                  </div>
                </div>
              ))
            )}
          </div>
        )}
      </div>
    </AuthenticatedShell>
  );
}
