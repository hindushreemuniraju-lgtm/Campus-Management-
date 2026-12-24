import { useCallback, useEffect, useState } from 'react';
import { Award, RefreshCw } from 'lucide-react';
import { Bar, BarChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { STUDENT_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { AssessmentResultStatusBadge } from '../../components/examination/MarksWidgets';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type {
  StudentMarksSummaryDto,
  StudentPublishedAssessmentDto,
} from '../../types/examination';

export function StudentMarksPage() {
  const { user } = useAuth();
  const [summary, setSummary] = useState<StudentMarksSummaryDto | null>(null);
  const [history, setHistory] = useState<StudentPublishedAssessmentDto[]>([]);
  const [subjectIdFilter, setSubjectIdFilter] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '15' });
      if (subjectIdFilter) params.set('subjectId', subjectIdFilter);

      const [sum, hist] = await Promise.all([
        apiRequest<StudentMarksSummaryDto>('/student/marks/summary'),
        apiRequest<PageResponse<StudentPublishedAssessmentDto>>(`/student/marks/history?${params.toString()}`),
      ]);
      setSummary(sum);
      setHistory(hist.content);
      setTotalPages(hist.totalPages);
      setTotalElements(hist.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load published marks.');
    } finally {
      setLoading(false);
    }
  }, [page, subjectIdFilter]);

  useEffect(() => {
    void load();
  }, [load]);

  const chartData = (summary?.recentMarks ?? [])
    .filter((m) => m.resultStatus === 'SCORED' && m.percentage !== null)
    .map((m) => ({
      label: `${m.subjectCode} (${m.componentCode ?? m.assessmentTitle.slice(0, 8)})`,
      percentage: Number(m.percentage),
    }));

  return (
    <AuthenticatedShell
      roleTitle="Internal Marks & Performance"
      userTitle={user?.loginIdentifier ?? 'Student'}
      navItems={STUDENT_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Award className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Published Internal Assessment Results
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

        {loading && <div className="bento-card h-40 animate-pulse" />}
        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        {summary && !summary.hasPublishedMarks && (
          <div className="bento-card p-8 text-center space-y-2">
            <p className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              No published marks recorded yet
            </p>
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              Only explicitly published internal assessment results appear here. Draft marks remain private until published by your lecturer.
            </p>
          </div>
        )}

        {summary && summary.hasPublishedMarks && (
          <>
            <div className="grid grid-cols-2 gap-4 sm:grid-cols-4 text-center text-xs">
              <div className="bento-card p-4">
                <div className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>{summary.publishedAssessmentsCount}</div>
                <div style={{ color: 'var(--text-secondary)' }}>Published Assessments</div>
              </div>
              <div className="bento-card p-4">
                <div className="text-lg font-bold" style={{ color: 'var(--status-success)' }}>{summary.scoredAssessmentsCount}</div>
                <div style={{ color: 'var(--text-secondary)' }}>Scored</div>
              </div>
              <div className="bento-card p-4">
                <div className="text-lg font-bold" style={{ color: 'var(--status-error)' }}>{summary.absentAssessmentsCount}</div>
                <div style={{ color: 'var(--text-secondary)' }}>Absent</div>
              </div>
              <div className="bento-card p-4">
                <div className="text-lg font-bold" style={{ color: 'var(--brand-primary)' }}>
                  {Number(summary.overallAveragePercentage).toFixed(2)}%
                </div>
                <div style={{ color: 'var(--text-secondary)' }}>Normalized Avg (Scored)</div>
              </div>
            </div>

            {chartData.length > 0 && (
              <div className="bento-card p-5 space-y-3">
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Normalized Assessment Percentage Comparison (0–100%)
                </h3>
                <div className="h-56 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={chartData}>
                      <XAxis dataKey="label" stroke="var(--text-secondary)" fontSize={11} />
                      <YAxis domain={[0, 100]} stroke="var(--text-secondary)" fontSize={12} />
                      <Tooltip />
                      <Bar dataKey="percentage" fill="var(--brand-primary)" radius={[8, 8, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            )}

            <div className="space-y-3">
              {summary.subjects.map((sub) => (
                <div key={sub.subjectId} className="bento-card p-5 space-y-3">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <h3 className="text-sm font-bold" style={{ color: 'var(--text-primary)' }}>
                        {sub.subjectCode} — {sub.subjectName} ({sub.subjectType})
                      </h3>
                      <p className="text-xs mt-0.5" style={{ color: sub.policyConfigured ? 'var(--brand-primary)' : 'var(--status-warning)' }}>
                        {sub.policyConfigured
                          ? sub.calculationExplanation
                          : 'Assessment Policy Not Configured — showing published raw marks only'}
                      </p>
                    </div>
                    {sub.calculatedInternalMarks !== null && sub.maxInternalMarks !== null && (
                      <div className="text-right">
                        <span className="text-base font-bold" style={{ color: 'var(--brand-primary)' }}>
                          {Number(sub.calculatedInternalMarks).toFixed(2)} / {sub.maxInternalMarks}
                        </span>
                        {sub.provisional && (
                          <p className="text-[11px]" style={{ color: 'var(--status-warning)' }}>Provisional</p>
                        )}
                      </div>
                    )}
                  </div>

                  <div className="space-y-2">
                    {sub.assessments.map((a) => (
                      <div key={a.markId} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--border-subtle)' }}>
                        <div>
                          <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                            {a.assessmentTitle} {a.componentCode ? `(${a.componentCode})` : ''}
                          </p>
                          <p style={{ color: 'var(--text-secondary)' }}>
                            {a.assessmentDate} · Max: {a.maxMarks}
                            {a.amended && ' · Amended'}
                          </p>
                        </div>
                        <div className="flex items-center gap-2">
                          <AssessmentResultStatusBadge status={a.resultStatus} />
                          <span className="font-bold text-sm" style={{ color: 'var(--text-primary)' }}>
                            {a.resultStatus === 'ABSENT' ? 'ABSENT' : `${a.rawMarks ?? 0} / ${a.maxMarks}`}
                          </span>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              ))}
            </div>

            <div className="bento-card p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Published Marks History ({totalElements})
                </h3>
                <select
                  aria-label="Filter marks by subject"
                  value={subjectIdFilter}
                  onChange={(e) => {
                    setPage(0);
                    setSubjectIdFilter(e.target.value);
                  }}
                  className="rounded-xl border px-3 py-1.5 text-xs"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  <option value="">All Subjects</option>
                  {summary.subjects.map((s) => (
                    <option key={s.subjectId} value={s.subjectId}>{s.subjectCode} — {s.subjectName}</option>
                  ))}
                </select>
              </div>

              <div className="space-y-2">
                {history.map((h) => (
                  <div key={h.markId} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--border-subtle)' }}>
                    <div>
                      <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                        {h.subjectCode} — {h.assessmentTitle}
                      </p>
                      <p style={{ color: 'var(--text-secondary)' }}>
                        {h.assessmentDate} · {h.resultStatus === 'SCORED' && h.percentage !== null ? `${Number(h.percentage).toFixed(2)}%` : h.resultStatus}
                      </p>
                    </div>
                    <span className="font-bold text-sm" style={{ color: 'var(--text-primary)' }}>
                      {h.resultStatus === 'ABSENT' ? 'ABSENT' : `${h.rawMarks ?? 0} / ${h.maxMarks}`}
                    </span>
                  </div>
                ))}
              </div>
              <PaginationBar page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
            </div>
          </>
        )}
      </div>
    </AuthenticatedShell>
  );
}
