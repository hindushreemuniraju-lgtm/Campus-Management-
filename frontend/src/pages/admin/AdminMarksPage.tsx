import { useCallback, useEffect, useState } from 'react';
import { Award, Download, FileCheck2, Printer, RefreshCw, ShieldCheck } from 'lucide-react';
import { Bar, BarChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { StatCard } from '../../components/dashboard/StatCard';
import { AssessmentStatusBadge } from '../../components/examination/MarksWidgets';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import type {
  AdminMarksOverviewDto,
  AdminStudentMarksReportRowDto,
  AssessmentSummaryDto,
  MarksAmendmentAuditDto,
} from '../../types/examination';

export function AdminMarksPage() {
  const { user } = useAuth();
  const [overview, setOverview] = useState<AdminMarksOverviewDto | null>(null);
  const [assessments, setAssessments] = useState<AssessmentSummaryDto[]>([]);
  const [reports, setReports] = useState<AdminStudentMarksReportRowDto[]>([]);
  const [audit, setAudit] = useState<MarksAmendmentAuditDto[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, assessPage, rep, aud] = await Promise.all([
        apiRequest<AdminMarksOverviewDto>('/admin/marks/overview'),
        apiRequest<PageResponse<AssessmentSummaryDto>>(`/admin/marks/assessments?page=${page}&size=10`),
        apiRequest<AdminStudentMarksReportRowDto[]>('/admin/marks/reports'),
        apiRequest<PageResponse<MarksAmendmentAuditDto>>('/admin/marks/audit?page=0&size=20'),
      ]);
      setOverview(ov);
      setAssessments(assessPage.content);
      setTotalPages(assessPage.totalPages);
      setTotalElements(assessPage.totalElements);
      setReports(rep);
      setAudit(aud.content);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load academic performance reports.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <AuthenticatedShell
      roleTitle="Marks & Performance"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 print:hidden">
          <div className="flex items-center gap-2">
            <Award className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Internal Marks Oversight & Reports
            </h2>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => void load()}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
            <a
              href={`${getApiBaseUrl()}/admin/marks/reports/export/csv`}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Download className="h-3.5 w-3.5" /> CSV
            </a>
            <a
              href={`${getApiBaseUrl()}/admin/marks/reports/export/xlsx`}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Download className="h-3.5 w-3.5" /> Excel
            </a>
            <button
              type="button"
              onClick={() => window.print()}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Printer className="h-3.5 w-3.5" /> Print
            </button>
          </div>
        </div>

        {loading && <div className="bento-card h-36 animate-pulse" />}
        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        {overview && (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard label="Published Assessments" value={overview.publishedAssessments} icon={FileCheck2} />
              <StatCard label="Draft Assessments" value={overview.draftAssessments} icon={FileCheck2} />
              <StatCard label="Active Policies" value={overview.activePolicies} icon={ShieldCheck} />
              <StatCard label="Published Student Marks" value={overview.totalPublishedStudentMarks} icon={Award} />
            </div>

            {overview.byDepartment.length > 0 && (
              <div className="bento-card p-5 space-y-3">
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Department-Wise Average Percentage (Published Assessments)
                </h3>
                <div className="h-56 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={overview.byDepartment}>
                      <XAxis dataKey="departmentCode" stroke="var(--text-secondary)" fontSize={12} />
                      <YAxis domain={[0, 100]} stroke="var(--text-secondary)" fontSize={12} />
                      <Tooltip />
                      <Bar dataKey="averagePercentage" fill="var(--brand-primary)" radius={[8, 8, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            )}
          </>
        )}

        {!loading && !error && (
        <div className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Assessments ({totalElements})
          </h3>
          {assessments.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No assessments created yet.</p>
          ) : (
            <div className="space-y-2">
              {assessments.map((a) => (
                <div key={a.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div>
                    <p className="font-semibold text-sm" style={{ color: 'var(--text-primary)' }}>
                      {a.subjectCode} — {a.assessmentTitle}
                    </p>
                    <p style={{ color: 'var(--text-secondary)' }}>
                      {a.departmentCode} Sem {a.semesterNumber} Sec {a.sectionName} · {a.lecturerName} · {a.assessmentDate} · Max: {a.maxMarks}
                    </p>
                  </div>
                  <AssessmentStatusBadge status={a.assessmentStatus} />
                </div>
              ))}
            </div>
          )}
          <PaginationBar page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
        </div>
        )}

        <div className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Student Academic Performance Report ({reports.length})
          </h3>
          {reports.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No published student marks recorded yet.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b text-xs" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                    <th className="py-2 pr-4">USN</th>
                    <th className="py-2 pr-4">Student</th>
                    <th className="py-2 pr-4">Published</th>
                    <th className="py-2 pr-4">Scored / Absent</th>
                    <th className="py-2">Average %</th>
                  </tr>
                </thead>
                <tbody>
                  {reports.map((r) => (
                    <tr key={r.studentId} className="border-b" style={{ borderColor: 'var(--border-subtle)' }}>
                      <td className="py-2 pr-4 font-semibold" style={{ color: 'var(--text-primary)' }}>{r.usn}</td>
                      <td className="py-2 pr-4" style={{ color: 'var(--text-primary)' }}>{r.studentName}</td>
                      <td className="py-2 pr-4 text-xs" style={{ color: 'var(--text-secondary)' }}>{r.totalAssessments}</td>
                      <td className="py-2 pr-4 text-xs" style={{ color: 'var(--text-secondary)' }}>{r.scoredAssessments} / {r.absentAssessments}</td>
                      <td className="py-2 font-semibold" style={{ color: 'var(--brand-primary)' }}>{Number(r.averagePercentage).toFixed(2)}%</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <div className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Published Marks Amendment Audit (Read-Only)
          </h3>
          {audit.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No published marks amendments recorded.</p>
          ) : (
            <div className="space-y-2">
              {audit.map((item) => (
                <div key={item.id} className="rounded-xl border p-3 text-xs space-y-1" style={{ borderColor: 'var(--border-subtle)' }}>
                  <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                    {item.usn} ({item.studentName}) · {item.subjectCode} — {item.assessmentTitle}
                  </p>
                  <p style={{ color: 'var(--text-secondary)' }}>
                    {item.previousStatus} ({item.previousMarks ?? '—'}) → {item.newStatus} ({item.newMarks ?? '—'}) · Reason: {item.amendmentReason}
                  </p>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </AuthenticatedShell>
  );
}
