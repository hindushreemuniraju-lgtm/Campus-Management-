import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, CheckCheck, Lock, Save, Search, Send } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import {
  AttendanceReviewDialog,
  AttendanceStatusToggle,
} from '../../components/attendance/AttendanceWidgets';
import { CorrectionDecisionDialog } from '../../components/attendance/AttendanceCorrectionCountdown';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { AttendanceSessionDetailDto, AttendanceStatus } from '../../types/attendance';

export function TeacherAttendanceRegisterPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();

  const [detail, setDetail] = useState<AttendanceSessionDetailDto | null>(null);
  const [marks, setMarks] = useState<Record<string, AttendanceStatus | null>>({});
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [reviewOpen, setReviewOpen] = useState(false);
  const [correctRecordTarget, setCorrectRecordTarget] = useState<{ recordId: string; usn: string } | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const load = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    try {
      const res = await apiRequest<AttendanceSessionDetailDto>(`/teacher/attendance/sessions/${id}`);
      setDetail(res);
      const nextMarks: Record<string, AttendanceStatus | null> = {};
      for (const st of res.roster) {
        nextMarks[st.studentId] = st.currentStatus;
      }
      setMarks(nextMarks);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load attendance register.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void load();
  }, [load]);

  const filteredRoster = useMemo(() => {
    if (!detail) return [];
    const q = search.trim().toLowerCase();
    if (!q) return detail.roster;
    return detail.roster.filter(
      (st) => st.usn.toLowerCase().includes(q) || st.studentName.toLowerCase().includes(q),
    );
  }, [detail, search]);

  const counts = useMemo(() => {
    const roster = detail?.roster ?? [];
    let present = 0;
    let absent = 0;
    let unmarked = 0;
    for (const st of roster) {
      const val = marks[st.studentId];
      if (val === 'PRESENT') present++;
      else if (val === 'ABSENT') absent++;
      else unmarked++;
    }
    return { total: roster.length, present, absent, unmarked };
  }, [detail, marks]);

  const isSubmitted = detail?.session.sessionStatus === 'SUBMITTED';

  const markAllPresent = () => {
    if (!detail || isSubmitted) return;
    const next: Record<string, AttendanceStatus | null> = { ...marks };
    for (const st of detail.roster) {
      next[st.studentId] = 'PRESENT';
    }
    setMarks(next);
    setFeedback('Marked all students in this roster as PRESENT (not yet submitted).');
  };

  const buildPayloadMarks = () => {
    if (!detail) return [];
    return detail.roster
      .filter((st) => marks[st.studentId] !== null && marks[st.studentId] !== undefined)
      .map((st) => ({
        studentId: st.studentId,
        status: marks[st.studentId] as AttendanceStatus,
      }));
  };

  const saveDraft = async () => {
    if (!detail || !id || isSubmitted) return;
    const payloadMarks = buildPayloadMarks();
    if (payloadMarks.length === 0) {
      setError('Mark at least one student before saving a draft.');
      return;
    }
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await apiRequest<AttendanceSessionDetailDto>(`/teacher/attendance/sessions/${id}/draft`, {
        method: 'PUT',
        body: JSON.stringify({
          version: detail.session.version,
          marks: payloadMarks,
        }),
      });
      setDetail(updated);
      setFeedback('Draft attendance saved.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save draft.');
    } finally {
      setSubmitting(false);
    }
  };

  const submitAttendance = async () => {
    if (!detail || !id || isSubmitted || counts.unmarked > 0) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await apiRequest<AttendanceSessionDetailDto>(`/teacher/attendance/sessions/${id}/submit`, {
        method: 'POST',
        body: JSON.stringify({
          version: detail.session.version,
          marks: buildPayloadMarks(),
        }),
      });
      setDetail(updated);
      setReviewOpen(false);
      setFeedback('Attendance submitted permanently. Original submission timestamp recorded.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to submit attendance.');
      setReviewOpen(false);
    } finally {
      setSubmitting(false);
    }
  };

  const submitDirectCorrection = async (reason: string) => {
    if (!correctRecordTarget) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      await apiRequest(`/teacher/attendance/records/${correctRecordTarget.recordId}/correct`, {
        method: 'POST',
        body: JSON.stringify({ reason }),
      });
      setCorrectRecordTarget(null);
      setFeedback(`Corrected ${correctRecordTarget.usn} from ABSENT to PRESENT.`);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to correct attendance.');
      setCorrectRecordTarget(null);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Attendance Register"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <Link
            to="/teacher/attendance"
            className="inline-flex items-center gap-1.5 text-xs font-semibold"
            style={{ color: 'var(--brand-primary)' }}
          >
            <ArrowLeft className="h-3.5 w-3.5" /> Back to Attendance
          </Link>
        </div>

        {loading && <div className="bento-card h-48 animate-pulse" />}
        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}
        {feedback && <div role="status" className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)' }}>{feedback}</div>}

        {detail && (
          <>
            <div className="bento-card p-5 space-y-3">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <p className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                    {detail.session.departmentCode} · {detail.session.academicYearLabel} · Sem {detail.session.semesterNumber} · Section {detail.session.sectionName}
                  </p>
                  <h2 className="text-lg font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>
                    {detail.session.subjectCode} — {detail.session.subjectName}
                  </h2>
                  <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                    Date: {detail.session.classDate} · {detail.session.startTime.slice(0, 5)}–{detail.session.endTime.slice(0, 5)}
                  </p>
                </div>

                <span
                  className="inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-semibold"
                  style={{
                    borderColor: isSubmitted ? 'var(--status-success)' : 'var(--status-warning)',
                    color: isSubmitted ? 'var(--status-success)' : 'var(--status-warning)',
                  }}
                >
                  {isSubmitted && <Lock className="h-3.5 w-3.5" />}
                  {detail.session.sessionStatus}
                </span>
              </div>

              {isSubmitted && detail.session.originalSubmittedAt && (
                <div className="rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--status-success)', color: 'var(--text-primary)' }}>
                  Submitted by <strong>{detail.session.submittedBy}</strong> at{' '}
                  <strong>{new Date(detail.session.originalSubmittedAt).toLocaleString()}</strong>. This register is read-only in Phase 7.
                </div>
              )}

              <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 text-xs">
                <div className="rounded-xl border p-3" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>{counts.total}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Total Roster</div>
                </div>
                <div className="rounded-xl border p-3" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="text-base font-bold" style={{ color: 'var(--status-success)' }}>{counts.present}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Present</div>
                </div>
                <div className="rounded-xl border p-3" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="text-base font-bold" style={{ color: 'var(--status-error)' }}>{counts.absent}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Absent</div>
                </div>
                <div className="rounded-xl border p-3" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="text-base font-bold" style={{ color: 'var(--status-warning)' }}>{counts.unmarked}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Unmarked</div>
                </div>
              </div>
            </div>

            <div className="bento-card p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <label className="relative flex items-center w-full sm:w-72">
                  <Search className="absolute left-3 h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
                  <input
                    placeholder="Filter by USN or student name..."
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                    className="w-full rounded-xl border pl-9 pr-3 py-2 text-sm"
                    style={{
                      backgroundColor: 'var(--bg-main)',
                      borderColor: 'var(--border-subtle)',
                      color: 'var(--text-primary)',
                    }}
                  />
                </label>

                {!isSubmitted && (
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      onClick={markAllPresent}
                      className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    >
                      <CheckCheck className="h-3.5 w-3.5" /> Mark All Present (Full Roster)
                    </button>
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => void saveDraft()}
                      className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold disabled:opacity-40"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    >
                      <Save className="h-3.5 w-3.5" /> Save Draft
                    </button>
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => setReviewOpen(true)}
                      className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
                      style={{ backgroundColor: 'var(--brand-primary)' }}
                    >
                      <Send className="h-3.5 w-3.5" /> Review & Submit
                    </button>
                  </div>
                )}
              </div>

              <div className="space-y-2">
                {filteredRoster.map((st) => (
                  <div
                    key={st.studentId}
                    className="flex flex-wrap items-center justify-between gap-3 rounded-xl border p-3 text-sm"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  >
                    <div>
                      <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                        {st.usn}
                      </span>{' '}
                      <span style={{ color: 'var(--text-primary)' }}>— {st.studentName}</span>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <AttendanceStatusToggle
                        studentName={st.studentName}
                        value={marks[st.studentId] ?? null}
                        disabled={isSubmitted}
                        onChange={(val) =>
                          setMarks((prev) => ({
                            ...prev,
                            [st.studentId]: val,
                          }))
                        }
                      />
                      {isSubmitted &&
                        st.currentStatus === 'ABSENT' &&
                        detail.session.correctionDeadlineAt &&
                        Date.now() < Date.parse(detail.session.correctionDeadlineAt) && (
                          <button
                            type="button"
                            onClick={() => setCorrectRecordTarget({ recordId: st.recordId, usn: st.usn })}
                            className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
                            style={{ borderColor: 'var(--brand-primary)', color: 'var(--brand-primary)' }}
                          >
                            Correct to Present
                          </button>
                        )}
                    </div>
                  </div>
                ))}
              </div>
            </div>

            <AttendanceReviewDialog
              open={reviewOpen}
              total={counts.total}
              present={counts.present}
              absent={counts.absent}
              unmarked={counts.unmarked}
              submitting={submitting}
              onCancel={() => setReviewOpen(false)}
              onConfirm={() => void submitAttendance()}
            />

            <CorrectionDecisionDialog
              open={correctRecordTarget !== null}
              title={`Direct Correction: ${correctRecordTarget?.usn ?? ''} (ABSENT → PRESENT)`}
              confirmLabel="Confirm Correction"
              submitting={submitting}
              onCancel={() => setCorrectRecordTarget(null)}
              onConfirm={(reason) => void submitDirectCorrection(reason)}
            />
          </>
        )}
      </div>
    </AuthenticatedShell>
  );
}
