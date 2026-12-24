import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, FileSpreadsheet, Lock, Save, Search, Send } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import {
  AssessmentResultStatusBadge,
  AssessmentStatusBadge,
  MarksAmendmentDialog,
  PublishMarksDialog,
} from '../../components/examination/MarksWidgets';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type {
  AssessmentDetailDto,
  AssessmentValidationResultDto,
  MarkResultStatus,
} from '../../types/examination';

interface DraftEntryState {
  status: MarkResultStatus;
  marks: string;
  remarks: string;
}

export function TeacherGradebookPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();

  const [detail, setDetail] = useState<AssessmentDetailDto | null>(null);
  const [entries, setEntries] = useState<Record<string, DraftEntryState>>({});
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [dirty, setDirty] = useState(false);
  const [validation, setValidation] = useState<AssessmentValidationResultDto | null>(null);
  const [publishOpen, setPublishOpen] = useState(false);
  const [amendTarget, setAmendTarget] = useState<{ markId: string; usn: string } | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const load = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    try {
      const res = await apiRequest<AssessmentDetailDto>(`/teacher/assessments/${id}`);
      setDetail(res);
      const next: Record<string, DraftEntryState> = {};
      for (const r of res.roster) {
        next[r.studentId] = {
          status: r.resultStatus,
          marks: r.rawMarks !== null ? String(r.rawMarks) : '',
          remarks: r.remarks ?? '',
        };
      }
      setEntries(next);
      setDirty(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load gradebook.');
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
      (r) => r.usn.toLowerCase().includes(q) || r.studentName.toLowerCase().includes(q),
    );
  }, [detail, search]);

  const counts = useMemo(() => {
    const roster = detail?.roster ?? [];
    let scored = 0;
    let absent = 0;
    let unmarked = 0;
    let sum = 0;
    for (const r of roster) {
      const e = entries[r.studentId];
      if (!e || e.status === 'UNMARKED') unmarked++;
      else if (e.status === 'ABSENT') absent++;
      else {
        scored++;
        const n = Number(e.marks);
        if (!Number.isNaN(n)) sum += n;
      }
    }
    return {
      total: roster.length,
      scored,
      absent,
      unmarked,
      avg: scored > 0 ? (sum / scored).toFixed(2) : '—',
    };
  }, [detail, entries]);

  const isPublished = detail?.assessment.assessmentStatus === 'PUBLISHED';

  const updateMarksInput = (studentId: string, val: string) => {
    setDirty(true);
    setEntries((prev) => ({
      ...prev,
      [studentId]: {
        ...(prev[studentId] ?? { status: 'UNMARKED', marks: '', remarks: '' }),
        status: val.trim() === '' ? 'UNMARKED' : 'SCORED',
        marks: val,
      },
    }));
  };

  const toggleAbsent = (studentId: string) => {
    setDirty(true);
    setEntries((prev) => {
      const cur = prev[studentId] ?? { status: 'UNMARKED', marks: '', remarks: '' };
      const nextStatus: MarkResultStatus = cur.status === 'ABSENT' ? 'UNMARKED' : 'ABSENT';
      return {
        ...prev,
        [studentId]: { ...cur, status: nextStatus, marks: nextStatus === 'ABSENT' ? '' : cur.marks },
      };
    });
  };

  const saveDraft = async () => {
    if (!detail || !id || isPublished) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const payload = detail.roster.map((r) => {
        const e = entries[r.studentId] ?? { status: 'UNMARKED' as MarkResultStatus, marks: '', remarks: '' };
        return {
          studentId: r.studentId,
          resultStatus: e.status,
          rawMarks: e.status === 'SCORED' ? Number(e.marks) : null,
          remarks: e.remarks.trim() || null,
        };
      });
      const updated = await apiRequest<AssessmentDetailDto>(`/teacher/assessments/${id}/draft`, {
        method: 'PUT',
        body: JSON.stringify({ version: detail.assessment.version, marks: payload }),
      });
      setDetail(updated);
      setDirty(false);
      setFeedback('Draft marks saved.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save draft marks.');
    } finally {
      setSubmitting(false);
    }
  };

  const openPublishReview = async () => {
    if (!id) return;
    if (dirty) {
      setError('Save your unsaved draft changes before reviewing for publication.');
      return;
    }
    setError(null);
    try {
      const val = await apiRequest<AssessmentValidationResultDto>(`/teacher/assessments/${id}/validate`, {
        method: 'POST',
      });
      setValidation(val);
      setPublishOpen(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Validation failed.');
    }
  };

  const confirmPublish = async () => {
    if (!detail || !id) return;
    setSubmitting(true);
    setError(null);
    try {
      const published = await apiRequest<AssessmentDetailDto>(`/teacher/assessments/${id}/publish`, {
        method: 'POST',
        body: JSON.stringify({ version: detail.assessment.version }),
      });
      setDetail(published);
      setPublishOpen(false);
      setFeedback('Assessment results published successfully.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to publish marks.');
    } finally {
      setSubmitting(false);
    }
  };

  const submitAmendment = async (payload: { newStatus: 'SCORED' | 'ABSENT'; newMarks: number | null; reason: string }) => {
    if (!id || !amendTarget) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await apiRequest<AssessmentDetailDto>(`/teacher/assessments/${id}/amend`, {
        method: 'POST',
        body: JSON.stringify({
          assessmentMarkId: amendTarget.markId,
          newStatus: payload.newStatus,
          newMarks: payload.newMarks,
          reason: payload.reason,
        }),
      });
      setDetail(updated);
      setAmendTarget(null);
      setFeedback('Published mark amended and audited.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Amendment rejected.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Assessment Gradebook"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <Link to="/teacher/marks" className="inline-flex items-center gap-1.5 text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
            <ArrowLeft className="h-3.5 w-3.5" /> Back to My Assessments
          </Link>
          {detail && !isPublished && (
            <Link
              to={`/teacher/marks/assessment/${detail.assessment.id}/upload`}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-semibold"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <FileSpreadsheet className="h-3.5 w-3.5" /> Upload CSV / Excel
            </Link>
          )}
        </div>

        {loading && <div className="bento-card h-40 animate-pulse" />}
        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}
        {feedback && <div className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)' }}>{feedback}</div>}

        {detail && (
          <>
            <div className="bento-card p-5 space-y-3">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <p className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                    {detail.assessment.subjectCode} — {detail.assessment.subjectName} · {detail.assessment.departmentCode} Sem {detail.assessment.semesterNumber} Sec {detail.assessment.sectionName}
                  </p>
                  <h2 className="text-lg font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>
                    {detail.assessment.assessmentTitle}
                  </h2>
                  <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                    Date: {detail.assessment.assessmentDate} · Max Marks: {detail.assessment.maxMarks}
                    {detail.assessment.policyName ? ` · Policy: ${detail.assessment.policyName}` : ' · Assessment Policy Not Configured'}
                  </p>
                </div>
                <AssessmentStatusBadge status={detail.assessment.assessmentStatus} />
              </div>

              <div className="grid grid-cols-2 gap-3 sm:grid-cols-5 text-center text-xs">
                <div className="rounded-xl border p-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="font-bold text-sm">{counts.total}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Eligible</div>
                </div>
                <div className="rounded-xl border p-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="font-bold text-sm" style={{ color: 'var(--status-success)' }}>{counts.scored}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Scored</div>
                </div>
                <div className="rounded-xl border p-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="font-bold text-sm" style={{ color: 'var(--status-error)' }}>{counts.absent}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Absent</div>
                </div>
                <div className="rounded-xl border p-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="font-bold text-sm" style={{ color: 'var(--status-warning)' }}>{counts.unmarked}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Unmarked</div>
                </div>
                <div className="rounded-xl border p-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="font-bold text-sm" style={{ color: 'var(--brand-primary)' }}>{counts.avg}</div>
                  <div style={{ color: 'var(--text-secondary)' }}>Average</div>
                </div>
              </div>
            </div>

            <div className="bento-card p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="relative flex-1 min-w-[220px]">
                  <Search className="h-4 w-4 absolute left-3 top-2.5" style={{ color: 'var(--text-secondary)' }} />
                  <input
                    aria-label="Search student by USN or name"
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                    placeholder="Search by USN or student name..."
                    className="w-full rounded-xl border pl-9 pr-3 py-2 text-xs"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </div>

                {!isPublished && (
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => void saveDraft()}
                      className="inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-2 text-xs font-semibold"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    >
                      <Save className="h-3.5 w-3.5" /> Save Draft
                    </button>
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => void openPublishReview()}
                      className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white"
                      style={{ backgroundColor: 'var(--brand-primary)' }}
                    >
                      <Send className="h-3.5 w-3.5" /> Review & Publish
                    </button>
                  </div>
                )}
              </div>

              {isPublished && (
                <p className="text-xs flex items-center gap-1.5" style={{ color: 'var(--text-secondary)' }}>
                  <Lock className="h-3.5 w-3.5" /> Published results are read-only unless an institutional marks amendment policy is enabled.
                </p>
              )}

              <div className="space-y-2">
                {filteredRoster.map((r) => {
                  const e = entries[r.studentId] ?? { status: r.resultStatus, marks: '', remarks: '' };
                  return (
                    <div
                      key={r.studentId}
                      className="flex flex-wrap items-center justify-between gap-3 rounded-xl border p-3 text-sm"
                      style={{ borderColor: 'var(--border-subtle)' }}
                    >
                      <div>
                        <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                          {r.usn} — {r.studentName}
                        </p>
                        <div className="mt-1">
                          <AssessmentResultStatusBadge status={isPublished ? r.resultStatus : e.status} />
                        </div>
                      </div>

                      {isPublished ? (
                        <div className="flex items-center gap-3 text-xs">
                          <span className="font-bold text-sm" style={{ color: 'var(--text-primary)' }}>
                            {r.resultStatus === 'ABSENT' ? 'ABSENT' : `${r.rawMarks ?? 0} / ${detail.assessment.maxMarks}`}
                          </span>
                          <button
                            type="button"
                            onClick={() => setAmendTarget({ markId: r.markId, usn: r.usn })}
                            className="rounded-xl border px-2.5 py-1 text-xs font-semibold"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                          >
                            Amend
                          </button>
                        </div>
                      ) : (
                        <div className="flex flex-wrap items-center gap-2">
                          <input
                            aria-label={`Marks for ${r.usn}`}
                            type="number"
                            step="0.01"
                            min="0"
                            max={detail.assessment.maxMarks}
                            disabled={e.status === 'ABSENT'}
                            value={e.marks}
                            onChange={(ev) => updateMarksInput(r.studentId, ev.target.value)}
                            placeholder={`0 - ${detail.assessment.maxMarks}`}
                            className="w-28 rounded-xl border px-3 py-1.5 text-xs"
                            style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                          />
                          <button
                            type="button"
                            aria-pressed={e.status === 'ABSENT'}
                            onClick={() => toggleAbsent(r.studentId)}
                            className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
                            style={{
                              backgroundColor: e.status === 'ABSENT' ? 'var(--status-error)' : 'var(--bg-main)',
                              borderColor: e.status === 'ABSENT' ? 'var(--status-error)' : 'var(--border-subtle)',
                              color: e.status === 'ABSENT' ? '#FFFFFF' : 'var(--text-primary)',
                            }}
                          >
                            Absent
                          </button>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          </>
        )}

        <PublishMarksDialog
          open={publishOpen}
          title={detail?.assessment.assessmentTitle ?? ''}
          validation={validation}
          submitting={submitting}
          onCancel={() => setPublishOpen(false)}
          onConfirm={() => void confirmPublish()}
        />

        <MarksAmendmentDialog
          open={amendTarget !== null}
          usn={amendTarget?.usn ?? ''}
          maxMarks={detail?.assessment.maxMarks ?? 100}
          submitting={submitting}
          onCancel={() => setAmendTarget(null)}
          onSubmit={(p) => void submitAmendment(p)}
        />
      </div>
    </AuthenticatedShell>
  );
}
