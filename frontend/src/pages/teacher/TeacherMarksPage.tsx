import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Award, Plus, RefreshCw } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { AssessmentStatusBadge } from '../../components/examination/MarksWidgets';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { ApiClientError, apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type { AssessmentSummaryDto } from '../../types/examination';

export function TeacherMarksPage() {
  const { user } = useAuth();
  const [assessments, setAssessments] = useState<AssessmentSummaryDto[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await apiRequest<PageResponse<AssessmentSummaryDto>>(
        `/teacher/assessments?page=${page}&size=10`,
      );
      setAssessments(res.content);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err) {
      if (err instanceof ApiClientError) {
        if (err.status === 401) {
          setError('Your session has expired. Please sign in again.');
        } else if (err.status === 403) {
          setError('Access denied: your active browser session does not have Lecturer access for Internal Marks.');
        } else if (err.isNetworkError || err.isTimeout) {
          setError('Network error while loading assessments. Check your connection and retry.');
        } else if (err.status >= 500) {
          setError('Server error while loading assessments. Please retry shortly.');
        } else {
          setError(err.message);
        }
      } else {
        setError(err instanceof Error ? err.message : 'Failed to load assessments.');
      }
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <AuthenticatedShell
      roleTitle="Internal Assessments & Marks"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Award className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              {loading || error ? 'My Assessments' : `My Assessments (${totalElements})`}
            </h2>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => void load()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
            <Link
              to="/teacher/marks/create"
              className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              <Plus className="h-3.5 w-3.5" /> Create Assessment
            </Link>
          </div>
        </div>

        {error && (
          <div role="alert" className="bento-card p-4 text-sm flex flex-wrap items-center justify-between gap-3" style={{ color: 'var(--status-error)' }}>
            <span>{error}</span>
            <button
              type="button"
              onClick={() => void load()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Retry
            </button>
          </div>
        )}

        {loading ? (
          <div className="bento-card h-36 animate-pulse" />
        ) : error ? null : assessments.length === 0 ? (
          <div className="bento-card p-8 text-center space-y-2">
            <p className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              No internal assessments created yet
            </p>
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              Create an assessment for one of your assigned subjects to enter or upload marks.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            {assessments.map((a) => (
              <div key={a.id} className="bento-card p-5 space-y-3">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                      {a.departmentCode} · Sem {a.semesterNumber} · Sec {a.sectionName} · {a.subjectCode}
                    </p>
                    <h3 className="text-base font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>
                      {a.assessmentTitle}
                    </h3>
                  </div>
                  <AssessmentStatusBadge status={a.assessmentStatus} />
                </div>

                <div className="text-xs space-y-1" style={{ color: 'var(--text-secondary)' }}>
                  <p>
                    Date: {a.assessmentDate} · Max Marks: {a.maxMarks}
                    {a.componentCode ? ` · Component: ${a.componentCode}` : ''}
                  </p>
                  <p>
                    Scored: {a.scoredCount}/{a.totalStudents} · Absent: {a.absentCount} · Unmarked: {a.unmarkedCount}
                    {a.averageScoredMarks !== null ? ` · Avg: ${Number(a.averageScoredMarks).toFixed(2)}` : ''}
                  </p>
                  {!a.policyId && (
                    <p style={{ color: 'var(--status-warning)' }}>
                      Assessment Policy Not Configured (raw marks mode)
                    </p>
                  )}
                </div>

                <div className="flex flex-wrap gap-2">
                  <Link
                    to={`/teacher/marks/assessment/${a.id}`}
                    className="rounded-xl px-4 py-2 text-xs font-semibold text-white"
                    style={{ backgroundColor: 'var(--brand-primary)' }}
                  >
                    {a.assessmentStatus === 'PUBLISHED' ? 'View Published Gradebook' : 'Open Gradebook'}
                  </Link>
                  {a.assessmentStatus === 'DRAFT' && (
                    <Link
                      to={`/teacher/marks/assessment/${a.id}/upload`}
                      className="rounded-xl border px-3.5 py-2 text-xs font-semibold"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    >
                      Bulk Upload CSV/Excel
                    </Link>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}

        <PaginationBar page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
      </div>
    </AuthenticatedShell>
  );
}
