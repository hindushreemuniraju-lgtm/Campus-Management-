import { useCallback, useEffect, useState } from 'react';
import { Archive, CheckCircle2, Play, Plus, RefreshCw, ShieldCheck } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { useAuth } from '../../context/authContextValue';
import { todayLocalIsoDate } from '../../utils/calendarDate';
import { apiRequest } from '../../services/apiClient';
import type {
  AbsentHandlingPolicy,
  AssessmentPolicyDto,
  CalculationStrategy,
  ComponentType,
  PolicyCalculationPreviewDto,
} from '../../types/examination';

interface AcademicYearOption {
  id: string;
  yearLabel: string;
}

interface DepartmentOption {
  id: string;
  code: string;
  name: string;
}

interface ComponentDraft {
  componentCode: string;
  componentName: string;
  componentType: ComponentType;
  maxRawMarks: string;
  weightPercentage: string;
  convertedMaxMarks: string;
  requiredComponent: boolean;
}

export function AdminAssessmentPoliciesPage() {
  const { user } = useAuth();
  const [policies, setPolicies] = useState<AssessmentPolicyDto[]>([]);
  const [years, setYears] = useState<AcademicYearOption[]>([]);
  const [departments, setDepartments] = useState<DepartmentOption[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [policyName, setPolicyName] = useState('');
  const [schemeCode, setSchemeCode] = useState('VTU_2025_ILLUSTRATIVE');
  const [academicYearId, setAcademicYearId] = useState('');
  const [departmentId, setDepartmentId] = useState('');
  const [subjectType, setSubjectType] = useState<'THEORY' | 'LABORATORY' | 'PROJECT' | 'ELECTIVE'>('THEORY');
  const [strategy, setStrategy] = useState<CalculationStrategy>('AVERAGE_OF_COMPONENTS');
  const [bestNCount, setBestNCount] = useState('2');
  const [maxInternalMarks, setMaxInternalMarks] = useState('50');
  const [minimumPassMarks, setMinimumPassMarks] = useState('');
  const [absentHandling, setAbsentHandling] = useState<AbsentHandlingPolicy>('TREAT_AS_ZERO_IN_AGGREGATE');
  const [effectiveFrom, setEffectiveFrom] = useState(() => todayLocalIsoDate());
  const [components, setComponents] = useState<ComponentDraft[]>([
    { componentCode: 'IA1', componentName: 'Internal Assessment 1', componentType: 'INTERNAL_TEST', maxRawMarks: '30', weightPercentage: '', convertedMaxMarks: '', requiredComponent: true },
    { componentCode: 'IA2', componentName: 'Internal Assessment 2', componentType: 'INTERNAL_TEST', maxRawMarks: '30', weightPercentage: '', convertedMaxMarks: '', requiredComponent: true },
  ]);

  const [previewResult, setPreviewResult] = useState<Record<string, PolicyCalculationPreviewDto>>({});

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [pol, yrs, depts] = await Promise.all([
        apiRequest<AssessmentPolicyDto[]>('/admin/assessment-policies'),
        apiRequest<AcademicYearOption[]>('/admin/academic-years'),
        apiRequest<{ content?: DepartmentOption[] } | DepartmentOption[]>('/admin/departments?page=0&size=100'),
      ]);
      const normalizedPolicies = Array.isArray(pol) ? pol : [];
      const normalizedYears = Array.isArray(yrs) ? yrs : [];
      const normalizedDepts = Array.isArray(depts)
        ? depts
        : Array.isArray(depts?.content)
          ? depts.content
          : [];
      setPolicies(normalizedPolicies);
      setYears(normalizedYears);
      setDepartments(normalizedDepts);
      if (!academicYearId && normalizedYears.length > 0) setAcademicYearId(normalizedYears[0].id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load assessment policies.');
    } finally {
      setLoading(false);
    }
  }, [academicYearId]);

  useEffect(() => {
    void load();
  }, [load]);

  const addComponentRow = () => {
    setComponents((prev) => [
      ...prev,
      {
        componentCode: `COMP${prev.length + 1}`,
        componentName: `Component ${prev.length + 1}`,
        componentType: 'ASSIGNMENT',
        maxRawMarks: '20',
        weightPercentage: '',
        convertedMaxMarks: '',
        requiredComponent: true,
      },
    ]);
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);
    try {
      await apiRequest<AssessmentPolicyDto>('/admin/assessment-policies', {
        method: 'POST',
        body: JSON.stringify({
          policyName: policyName.trim(),
          schemeCode: schemeCode.trim(),
          academicYearId,
          departmentId: departmentId || null,
          subjectType,
          calculationStrategy: strategy,
          bestNCount: strategy === 'BEST_N_AVERAGE' ? Number(bestNCount) : null,
          maxInternalMarks: Number(maxInternalMarks),
          minimumPassMarks: minimumPassMarks ? Number(minimumPassMarks) : null,
          decimalScale: 2,
          absentHandling,
          effectiveFrom,
          effectiveTo: null,
          components: components.map((c, idx) => ({
            componentCode: c.componentCode.trim(),
            componentName: c.componentName.trim(),
            componentType: c.componentType,
            maxRawMarks: Number(c.maxRawMarks),
            weightPercentage: c.weightPercentage ? Number(c.weightPercentage) : null,
            convertedMaxMarks: c.convertedMaxMarks ? Number(c.convertedMaxMarks) : null,
            requiredComponent: c.requiredComponent,
            displayOrder: idx + 1,
          })),
        }),
      });
      setPolicyName('');
      setFeedback('Draft assessment policy created.');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create policy.');
    }
  };

  const activate = async (id: string) => {
    setError(null);
    setFeedback(null);
    try {
      await apiRequest(`/admin/assessment-policies/${id}/activate`, { method: 'POST' });
      setFeedback('Policy activated. Any prior active policy for the same context was archived.');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to activate policy.');
    }
  };

  const archive = async (id: string) => {
    setError(null);
    try {
      await apiRequest(`/admin/assessment-policies/${id}/archive`, { method: 'POST' });
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to archive policy.');
    }
  };

  const previewPolicy = async (p: AssessmentPolicyDto) => {
    setError(null);
    try {
      const sampleInputs = (p.components ?? []).map((c) => ({
        componentCode: c.componentCode,
        rawMarks: Number((c.maxRawMarks * 0.8).toFixed(2)),
        absent: false,
      }));
      if (sampleInputs.length === 0) {
        setError('This policy has no components to preview.');
        return;
      }
      const res = await apiRequest<PolicyCalculationPreviewDto>(`/admin/assessment-policies/${p.id}/preview`, {
        method: 'POST',
        body: JSON.stringify(sampleInputs),
      });
      setPreviewResult((prev) => ({ ...prev, [p.id]: res }));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Preview calculation failed.');
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Assessment Policies"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Configurable Assessment Policies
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

        <div className="bento-card p-4 text-xs" style={{ color: 'var(--text-secondary)' }}>
          Configure institutional / VTU scheme-specific internal assessment policies without hardcoding universal mark splits. When no active policy exists for a context, lecturers can still record raw marks and student dashboards clearly display <strong>Assessment Policy Not Configured</strong>.
        </div>

        {error && (
          <div role="alert" className="bento-card p-4 text-sm flex flex-wrap items-center justify-between gap-3" style={{ color: 'var(--status-error)' }}>
            <span>{error}</span>
            <button
              type="button"
              onClick={() => void load()}
              className="rounded-xl border px-3 py-1 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              Retry
            </button>
          </div>
        )}
        {feedback && <div className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)' }}>{feedback}</div>}

        <form onSubmit={(e) => void handleCreate(e)} className="bento-card p-5 space-y-4">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Create Draft Assessment Policy
          </h3>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4 text-xs">
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Policy Name</span>
              <input
                required
                value={policyName}
                onChange={(e) => setPolicyName(e.target.value)}
                placeholder="e.g. VTU 2025 Theory IA"
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              />
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Scheme Code</span>
              <input
                required
                value={schemeCode}
                onChange={(e) => setSchemeCode(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              />
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Academic Year</span>
              <select
                required
                value={academicYearId}
                onChange={(e) => setAcademicYearId(e.target.value)}
                disabled={years.length === 0}
                className="w-full rounded-xl border px-3 py-2 text-sm disabled:opacity-60"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                {years.length === 0 ? (
                  <option value="">No academic years configured</option>
                ) : (
                  years.map((y) => <option key={y.id} value={y.id}>{y.yearLabel}</option>)
                )}
              </select>
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Department (Optional)</span>
              <select
                value={departmentId}
                onChange={(e) => setDepartmentId(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <option value="">All Departments</option>
                {departments.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
              </select>
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Subject Type</span>
              <select
                value={subjectType}
                onChange={(e) => setSubjectType(e.target.value as 'THEORY' | 'LABORATORY' | 'PROJECT' | 'ELECTIVE')}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <option value="THEORY">THEORY</option>
                <option value="LABORATORY">LABORATORY</option>
                <option value="PROJECT">PROJECT</option>
                <option value="ELECTIVE">ELECTIVE</option>
              </select>
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Calculation Strategy</span>
              <select
                value={strategy}
                onChange={(e) => setStrategy(e.target.value as CalculationStrategy)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <option value="AVERAGE_OF_COMPONENTS">AVERAGE_OF_COMPONENTS</option>
                <option value="SUM_OF_COMPONENTS">SUM_OF_COMPONENTS</option>
                <option value="WEIGHTED_SUM">WEIGHTED_SUM</option>
                <option value="BEST_N_AVERAGE">BEST_N_AVERAGE</option>
                <option value="SCALED_SUM">SCALED_SUM</option>
              </select>
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Max Internal Marks</span>
              <input
                type="number"
                step="0.01"
                required
                value={maxInternalMarks}
                onChange={(e) => setMaxInternalMarks(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              />
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Absent Handling</span>
              <select
                value={absentHandling}
                onChange={(e) => setAbsentHandling(e.target.value as AbsentHandlingPolicy)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <option value="TREAT_AS_ZERO_IN_AGGREGATE">TREAT_AS_ZERO_IN_AGGREGATE</option>
                <option value="EXCLUDE_FROM_AVERAGE">EXCLUDE_FROM_AVERAGE</option>
                <option value="REQUIRE_ALL_COMPONENTS">REQUIRE_ALL_COMPONENTS</option>
              </select>
            </label>
            {strategy === 'BEST_N_AVERAGE' && (
              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Best-N Count</span>
                <input
                  type="number"
                  min={1}
                  value={bestNCount}
                  onChange={(e) => setBestNCount(e.target.value)}
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
              </label>
            )}
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Min Pass Marks (Optional)</span>
              <input
                type="number"
                step="0.01"
                value={minimumPassMarks}
                onChange={(e) => setMinimumPassMarks(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              />
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Effective From</span>
              <input
                type="date"
                required
                value={effectiveFrom}
                onChange={(e) => setEffectiveFrom(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              />
            </label>
          </div>

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>Policy Components</span>
              <button
                type="button"
                onClick={addComponentRow}
                className="inline-flex items-center gap-1 rounded-xl border px-2.5 py-1 text-xs font-medium"
                style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
              >
                <Plus className="h-3.5 w-3.5" /> Add Component
              </button>
            </div>
            {components.map((c, idx) => (
              <div key={idx} className="grid grid-cols-2 gap-2 sm:grid-cols-6 text-xs">
                <input
                  value={c.componentCode}
                  onChange={(e) => setComponents((p) => p.map((x, i) => i === idx ? { ...x, componentCode: e.target.value } : x))}
                  placeholder="Code"
                  className="rounded-xl border px-2.5 py-1.5"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
                <input
                  value={c.componentName}
                  onChange={(e) => setComponents((p) => p.map((x, i) => i === idx ? { ...x, componentName: e.target.value } : x))}
                  placeholder="Name"
                  className="rounded-xl border px-2.5 py-1.5"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
                <select
                  value={c.componentType}
                  onChange={(e) => setComponents((p) => p.map((x, i) => i === idx ? { ...x, componentType: e.target.value as ComponentType } : x))}
                  className="rounded-xl border px-2.5 py-1.5"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  <option value="INTERNAL_TEST">INTERNAL_TEST</option>
                  <option value="ASSIGNMENT">ASSIGNMENT</option>
                  <option value="QUIZ">QUIZ</option>
                  <option value="LABORATORY">LABORATORY</option>
                  <option value="SEMINAR">SEMINAR</option>
                </select>
                <input
                  type="number"
                  step="0.01"
                  value={c.maxRawMarks}
                  onChange={(e) => setComponents((p) => p.map((x, i) => i === idx ? { ...x, maxRawMarks: e.target.value } : x))}
                  placeholder="Max Raw"
                  className="rounded-xl border px-2.5 py-1.5"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
                <input
                  type="number"
                  step="0.01"
                  value={c.weightPercentage}
                  onChange={(e) => setComponents((p) => p.map((x, i) => i === idx ? { ...x, weightPercentage: e.target.value } : x))}
                  placeholder="Weight %"
                  className="rounded-xl border px-2.5 py-1.5"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
                <input
                  type="number"
                  step="0.01"
                  value={c.convertedMaxMarks}
                  onChange={(e) => setComponents((p) => p.map((x, i) => i === idx ? { ...x, convertedMaxMarks: e.target.value } : x))}
                  placeholder="Converted Max"
                  className="rounded-xl border px-2.5 py-1.5"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
              </div>
            ))}
          </div>

          {!loading && years.length === 0 && (
            <p className="text-xs" style={{ color: 'var(--status-warning)' }}>
              No academic years exist yet. Configure an academic year in Academic Setup before creating an assessment policy.
            </p>
          )}

          <button
            type="submit"
            disabled={years.length === 0}
            className="rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-50"
            style={{ backgroundColor: 'var(--brand-primary)' }}
          >
            Save Draft Policy
          </button>
        </form>

        {loading ? (
          <div className="bento-card h-36 animate-pulse" />
        ) : policies.length === 0 ? (
          <div className="bento-card p-6 text-center text-sm" style={{ color: 'var(--text-secondary)' }}>
            No assessment policies configured yet. Create a draft policy above to define scheme-specific internal assessment rules.
          </div>
        ) : (
          <div className="space-y-3">
            {policies.map((p) => (
              <div key={p.id} className="bento-card p-5 space-y-3">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                      {p.schemeCode} · {p.academicYearLabel} · {p.departmentCode ?? 'All Depts'} · {p.subjectType} · v{p.versionNumber}
                    </p>
                    <h4 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
                      {p.policyName}
                    </h4>
                    <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                      Strategy: {p.calculationStrategy} · Max Internal: {p.maxInternalMarks} · Absent: {p.absentHandling}
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="rounded-full border px-2.5 py-0.5 text-[11px] font-semibold" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                      {p.policyStatus}
                    </span>
                    <button
                      type="button"
                      onClick={() => void previewPolicy(p)}
                      className="inline-flex items-center gap-1 rounded-xl border px-2.5 py-1 text-xs font-medium"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    >
                      <Play className="h-3 w-3" /> Preview (80% Fictional)
                    </button>
                    {p.policyStatus === 'DRAFT' && (
                      <button
                        type="button"
                        onClick={() => void activate(p.id)}
                        className="inline-flex items-center gap-1 rounded-xl px-3 py-1 text-xs font-semibold text-white"
                        style={{ backgroundColor: 'var(--status-success)' }}
                      >
                        <CheckCircle2 className="h-3 w-3" /> Activate
                      </button>
                    )}
                    {p.policyStatus !== 'ARCHIVED' && (
                      <button
                        type="button"
                        onClick={() => void archive(p.id)}
                        className="inline-flex items-center gap-1 rounded-xl border px-2.5 py-1 text-xs font-medium"
                        style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}
                      >
                        <Archive className="h-3 w-3" /> Archive
                      </button>
                    )}
                  </div>
                </div>

                {previewResult[p.id] && (
                  <p className="text-xs rounded-xl border p-2.5" style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}>
                    Preview Result: {previewResult[p.id].explanation}
                  </p>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </AuthenticatedShell>
  );
}
