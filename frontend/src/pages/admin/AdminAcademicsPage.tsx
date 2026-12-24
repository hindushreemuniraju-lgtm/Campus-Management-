import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Building2, CheckCircle2, Plus, RefreshCw, XCircle } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';

interface DepartmentDto {
  id: string;
  code: string;
  name: string;
  active: boolean;
}

interface AcademicYearDto {
  id: string;
  yearLabel: string;
  startDate: string;
  endDate: string;
  active: boolean;
}

interface SemesterDto {
  id: string;
  academicYearId: string;
  yearLabel: string;
  semesterNumber: number;
  startDate: string;
  endDate: string;
  active: boolean;
}

interface SectionDto {
  id: string;
  departmentId: string;
  departmentCode: string;
  semesterId: string;
  semesterNumber: number;
  sectionName: string;
  active: boolean;
}

type SubjectType = 'THEORY' | 'LAB' | 'ELECTIVE' | 'PROJECT';

interface SubjectDto {
  id: string;
  code: string;
  name: string;
  credits: number;
  subjectType: SubjectType;
  active: boolean;
}

type TabKey = 'departments' | 'years' | 'semesters' | 'sections' | 'subjects';

export function AdminAcademicsPage() {
  const { user } = useAuth();
  const [tab, setTab] = useState<TabKey>('departments');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [departments, setDepartments] = useState<DepartmentDto[]>([]);
  const [deptPage, setDeptPage] = useState(0);
  const [deptMeta, setDeptMeta] = useState({ totalPages: 0, totalElements: 0 });
  const [years, setYears] = useState<AcademicYearDto[]>([]);
  const [semesters, setSemesters] = useState<SemesterDto[]>([]);
  const [sections, setSections] = useState<SectionDto[]>([]);
  const [subjects, setSubjects] = useState<SubjectDto[]>([]);
  const [subjectPage, setSubjectPage] = useState(0);
  const [subjectMeta, setSubjectMeta] = useState({ totalPages: 0, totalElements: 0 });

  // Form states
  const [deptCode, setDeptCode] = useState('');
  const [deptName, setDeptName] = useState('');
  const [yearLabel, setYearLabel] = useState('');
  const [yearStart, setYearStart] = useState('');
  const [yearEnd, setYearEnd] = useState('');
  const [semYearId, setSemYearId] = useState('');
  const [semNumber, setSemNumber] = useState('1');
  const [semStart, setSemStart] = useState('');
  const [semEnd, setSemEnd] = useState('');
  const [secDeptId, setSecDeptId] = useState('');
  const [secSemId, setSecSemId] = useState('');
  const [secName, setSecName] = useState('');
  const [subCode, setSubCode] = useState('');
  const [subName, setSubName] = useState('');
  const [subCredits, setSubCredits] = useState('4');
  const [subType, setSubType] = useState<SubjectType>('THEORY');

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [deptRes, yrRes, semRes, secRes, subRes] = await Promise.all([
        apiRequest<PageResponse<DepartmentDto>>(`/admin/departments?page=${deptPage}&size=20`),
        apiRequest<AcademicYearDto[]>('/admin/academic-years'),
        apiRequest<SemesterDto[]>('/admin/semesters'),
        apiRequest<SectionDto[]>('/admin/sections'),
        apiRequest<PageResponse<SubjectDto>>(`/admin/subjects?page=${subjectPage}&size=20`),
      ]);
      setDepartments(deptRes.content);
      setDeptMeta({ totalPages: deptRes.totalPages, totalElements: deptRes.totalElements });
      setYears(yrRes);
      setSemesters(semRes);
      setSections(secRes);
      setSubjects(subRes.content);
      setSubjectMeta({ totalPages: subRes.totalPages, totalElements: subRes.totalElements });
      if (!semYearId && yrRes.length > 0) setSemYearId(yrRes[0].id);
      if (!secDeptId && deptRes.content.length > 0) setSecDeptId(deptRes.content[0].id);
      if (!secSemId && semRes.length > 0) setSecSemId(semRes[0].id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load academic master data.');
    } finally {
      setLoading(false);
    }
  }, [deptPage, subjectPage, semYearId, secDeptId, secSemId]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const handleAction = async (fn: () => Promise<void>, successMessage: string) => {
    setError(null);
    setFeedback(null);
    try {
      await fn();
      setFeedback(successMessage);
      await loadAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Operation failed.');
    }
  };

  const onCreateDepartment = (e: FormEvent) => {
    e.preventDefault();
    void handleAction(async () => {
      await apiRequest('/admin/departments', {
        method: 'POST',
        body: JSON.stringify({ code: deptCode, name: deptName }),
      });
      setDeptCode('');
      setDeptName('');
    }, 'Department created.');
  };

  const onCreateYear = (e: FormEvent) => {
    e.preventDefault();
    void handleAction(async () => {
      await apiRequest('/admin/academic-years', {
        method: 'POST',
        body: JSON.stringify({ yearLabel, startDate: yearStart, endDate: yearEnd }),
      });
      setYearLabel('');
      setYearStart('');
      setYearEnd('');
    }, 'Academic year created.');
  };

  const onCreateSemester = (e: FormEvent) => {
    e.preventDefault();
    void handleAction(async () => {
      await apiRequest('/admin/semesters', {
        method: 'POST',
        body: JSON.stringify({
          academicYearId: semYearId,
          semesterNumber: Number(semNumber),
          startDate: semStart,
          endDate: semEnd,
        }),
      });
      setSemStart('');
      setSemEnd('');
    }, 'Semester created.');
  };

  const onCreateSection = (e: FormEvent) => {
    e.preventDefault();
    void handleAction(async () => {
      await apiRequest('/admin/sections', {
        method: 'POST',
        body: JSON.stringify({ departmentId: secDeptId, semesterId: secSemId, sectionName: secName }),
      });
      setSecName('');
    }, 'Section created.');
  };

  const onCreateSubject = (e: FormEvent) => {
    e.preventDefault();
    void handleAction(async () => {
      await apiRequest('/admin/subjects', {
        method: 'POST',
        body: JSON.stringify({
          code: subCode,
          name: subName,
          credits: Number(subCredits),
          subjectType: subType,
        }),
      });
      setSubCode('');
      setSubName('');
    }, 'Subject created.');
  };

  const tabs: { key: TabKey; label: string }[] = [
    { key: 'departments', label: 'Departments' },
    { key: 'years', label: 'Academic Years' },
    { key: 'semesters', label: 'Semesters' },
    { key: 'sections', label: 'Sections' },
    { key: 'subjects', label: 'Subjects' },
  ];

  const inputStyle = {
    backgroundColor: 'var(--bg-main)',
    borderColor: 'var(--border-subtle)',
    color: 'var(--text-primary)',
  };

  return (
    <AuthenticatedShell
      roleTitle="Academic Structure"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Building2 className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Academic Master Data
            </h2>
          </div>
          <button
            type="button"
            onClick={() => void loadAll()}
            className="inline-flex items-center gap-1.5 rounded-xl px-3 py-1.5 text-xs font-medium border"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
        </div>

        <div className="flex flex-wrap gap-2">
          {tabs.map((t) => {
            const active = tab === t.key;
            return (
              <button
                key={t.key}
                type="button"
                onClick={() => setTab(t.key)}
                className="rounded-xl px-3.5 py-2 text-xs font-semibold transition-colors border"
                style={{
                  backgroundColor: active ? 'var(--brand-primary)' : 'var(--bg-card)',
                  borderColor: active ? 'var(--brand-primary)' : 'var(--border-subtle)',
                  color: active ? '#FFFFFF' : 'var(--text-primary)',
                }}
              >
                {t.label}
              </button>
            );
          })}
        </div>

        {error && (
          <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>
            {error}
          </div>
        )}
        {feedback && (
          <div role="status" className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)' }}>
            {feedback}
          </div>
        )}

        {tab === 'departments' && (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
            <form onSubmit={onCreateDepartment} className="bento-card p-5 space-y-3">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                New Department
              </h3>
              <input
                required
                placeholder="Code (e.g. ISE)"
                value={deptCode}
                onChange={(e) => setDeptCode(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              />
              <input
                required
                placeholder="Department Name"
                value={deptName}
                onChange={(e) => setDeptName(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              />
              <button
                type="submit"
                className="w-full inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                <Plus className="h-3.5 w-3.5" /> Add Department
              </button>
            </form>

            <div className="bento-card p-5 lg:col-span-2 space-y-3">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Departments ({deptMeta.totalElements})
              </h3>
              {loading ? (
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading...</p>
              ) : (
                <div className="space-y-2">
                  {departments.map((d) => (
                    <div
                      key={d.id}
                      className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-sm"
                      style={{ borderColor: 'var(--border-subtle)' }}
                    >
                      <div>
                        <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>{d.code}</span>{' '}
                        <span style={{ color: 'var(--text-secondary)' }}>— {d.name}</span>
                      </div>
                      <button
                        type="button"
                        onClick={() =>
                          void handleAction(
                            () =>
                              apiRequest(`/admin/departments/${d.id}`, {
                                method: 'PATCH',
                                body: JSON.stringify({ active: !d.active }),
                              }),
                            `Department ${d.code} ${d.active ? 'deactivated' : 'activated'}.`,
                          )
                        }
                        className="inline-flex items-center gap-1 rounded-lg border px-2.5 py-1 text-xs font-medium"
                        style={{
                          borderColor: 'var(--border-subtle)',
                          color: d.active ? 'var(--status-success)' : 'var(--status-warning)',
                        }}
                      >
                        {d.active ? <CheckCircle2 className="h-3.5 w-3.5" /> : <XCircle className="h-3.5 w-3.5" />}
                        {d.active ? 'Active' : 'Inactive'}
                      </button>
                    </div>
                  ))}
                  {departments.length === 0 && (
                    <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No departments found.</p>
                  )}
                </div>
              )}
              <PaginationBar
                page={deptPage}
                totalPages={deptMeta.totalPages}
                totalElements={deptMeta.totalElements}
                onPageChange={setDeptPage}
              />
            </div>
          </div>
        )}

        {tab === 'years' && (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
            <form onSubmit={onCreateYear} className="bento-card p-5 space-y-3">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                New Academic Year
              </h3>
              <input
                required
                placeholder="Label (e.g. 2027-28)"
                value={yearLabel}
                onChange={(e) => setYearLabel(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              />
              <label className="block text-xs" style={{ color: 'var(--text-secondary)' }}>
                Start Date
                <input
                  required
                  type="date"
                  value={yearStart}
                  onChange={(e) => setYearStart(e.target.value)}
                  className="mt-1 w-full rounded-xl border px-3 py-2 text-sm"
                  style={inputStyle}
                />
              </label>
              <label className="block text-xs" style={{ color: 'var(--text-secondary)' }}>
                End Date
                <input
                  required
                  type="date"
                  value={yearEnd}
                  onChange={(e) => setYearEnd(e.target.value)}
                  className="mt-1 w-full rounded-xl border px-3 py-2 text-sm"
                  style={inputStyle}
                />
              </label>
              <button
                type="submit"
                className="w-full inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                <Plus className="h-3.5 w-3.5" /> Add Academic Year
              </button>
            </form>

            <div className="bento-card p-5 lg:col-span-2 space-y-2">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Academic Years ({years.length})
              </h3>
              {years.map((y) => (
                <div
                  key={y.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-sm"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <div>
                    <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>{y.yearLabel}</span>
                    <span className="ml-2 text-xs" style={{ color: 'var(--text-secondary)' }}>
                      {y.startDate} to {y.endDate}
                    </span>
                  </div>
                  <button
                    type="button"
                    onClick={() =>
                      void handleAction(
                        () =>
                          apiRequest(`/admin/academic-years/${y.id}`, {
                            method: 'PATCH',
                            body: JSON.stringify({ active: !y.active }),
                          }),
                        `Academic year ${y.yearLabel} updated.`,
                      )
                    }
                    className="rounded-lg border px-2.5 py-1 text-xs font-medium"
                    style={{
                      borderColor: 'var(--border-subtle)',
                      color: y.active ? 'var(--status-success)' : 'var(--status-warning)',
                    }}
                  >
                    {y.active ? 'Active' : 'Inactive'}
                  </button>
                </div>
              ))}
            </div>
          </div>
        )}

        {tab === 'semesters' && (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
            <form onSubmit={onCreateSemester} className="bento-card p-5 space-y-3">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                New Semester
              </h3>
              <select
                required
                value={semYearId}
                onChange={(e) => setSemYearId(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              >
                {years.map((y) => (
                  <option key={y.id} value={y.id}>{y.yearLabel}</option>
                ))}
              </select>
              <input
                required
                type="number"
                min={1}
                max={12}
                value={semNumber}
                onChange={(e) => setSemNumber(e.target.value)}
                placeholder="Semester Number (1-12)"
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              />
              <input
                required
                type="date"
                value={semStart}
                onChange={(e) => setSemStart(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              />
              <input
                required
                type="date"
                value={semEnd}
                onChange={(e) => setSemEnd(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              />
              <button
                type="submit"
                className="w-full inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                <Plus className="h-3.5 w-3.5" /> Add Semester
              </button>
            </form>

            <div className="bento-card p-5 lg:col-span-2 space-y-2">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Semesters ({semesters.length})
              </h3>
              {semesters.map((s) => (
                <div
                  key={s.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-sm"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <div>
                    <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                      Semester {s.semesterNumber}
                    </span>
                    <span className="ml-2 text-xs" style={{ color: 'var(--text-secondary)' }}>
                      ({s.yearLabel}) · {s.startDate} to {s.endDate}
                    </span>
                  </div>
                  <button
                    type="button"
                    onClick={() =>
                      void handleAction(
                        () =>
                          apiRequest(`/admin/semesters/${s.id}`, {
                            method: 'PATCH',
                            body: JSON.stringify({ active: !s.active }),
                          }),
                        `Semester ${s.semesterNumber} updated.`,
                      )
                    }
                    className="rounded-lg border px-2.5 py-1 text-xs font-medium"
                    style={{
                      borderColor: 'var(--border-subtle)',
                      color: s.active ? 'var(--status-success)' : 'var(--status-warning)',
                    }}
                  >
                    {s.active ? 'Active' : 'Inactive'}
                  </button>
                </div>
              ))}
            </div>
          </div>
        )}

        {tab === 'sections' && (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
            <form onSubmit={onCreateSection} className="bento-card p-5 space-y-3">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                New Section
              </h3>
              <select
                required
                value={secDeptId}
                onChange={(e) => setSecDeptId(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              >
                {departments.map((d) => (
                  <option key={d.id} value={d.id}>{d.code} — {d.name}</option>
                ))}
              </select>
              <select
                required
                value={secSemId}
                onChange={(e) => setSecSemId(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              >
                {semesters.map((s) => (
                  <option key={s.id} value={s.id}>Sem {s.semesterNumber} ({s.yearLabel})</option>
                ))}
              </select>
              <input
                required
                placeholder="Section Name (e.g. C)"
                value={secName}
                onChange={(e) => setSecName(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              />
              <button
                type="submit"
                className="w-full inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                <Plus className="h-3.5 w-3.5" /> Add Section
              </button>
            </form>

            <div className="bento-card p-5 lg:col-span-2 space-y-2">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Sections ({sections.length})
              </h3>
              {sections.map((sec) => (
                <div
                  key={sec.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-sm"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <div>
                    <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                      {sec.departmentCode} · Sem {sec.semesterNumber} · Section {sec.sectionName}
                    </span>
                  </div>
                  <button
                    type="button"
                    onClick={() =>
                      void handleAction(
                        () =>
                          apiRequest(`/admin/sections/${sec.id}`, {
                            method: 'PATCH',
                            body: JSON.stringify({ active: !sec.active }),
                          }),
                        `Section ${sec.sectionName} updated.`,
                      )
                    }
                    className="rounded-lg border px-2.5 py-1 text-xs font-medium"
                    style={{
                      borderColor: 'var(--border-subtle)',
                      color: sec.active ? 'var(--status-success)' : 'var(--status-warning)',
                    }}
                  >
                    {sec.active ? 'Active' : 'Inactive'}
                  </button>
                </div>
              ))}
            </div>
          </div>
        )}

        {tab === 'subjects' && (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
            <form onSubmit={onCreateSubject} className="bento-card p-5 space-y-3">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                New Subject
              </h3>
              <input
                required
                placeholder="Subject Code (e.g. CS303)"
                value={subCode}
                onChange={(e) => setSubCode(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              />
              <input
                required
                placeholder="Subject Name"
                value={subName}
                onChange={(e) => setSubName(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={inputStyle}
              />
              <div className="grid grid-cols-2 gap-2">
                <input
                  required
                  type="number"
                  min={0}
                  max={10}
                  value={subCredits}
                  onChange={(e) => setSubCredits(e.target.value)}
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  style={inputStyle}
                />
                <select
                  value={subType}
                  onChange={(e) => setSubType(e.target.value as SubjectType)}
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  style={inputStyle}
                >
                  <option value="THEORY">THEORY</option>
                  <option value="LAB">LAB</option>
                  <option value="ELECTIVE">ELECTIVE</option>
                  <option value="PROJECT">PROJECT</option>
                </select>
              </div>
              <button
                type="submit"
                className="w-full inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                <Plus className="h-3.5 w-3.5" /> Add Subject
              </button>
            </form>

            <div className="bento-card p-5 lg:col-span-2 space-y-3">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Subjects ({subjectMeta.totalElements})
              </h3>
              <div className="space-y-2">
                {subjects.map((sub) => (
                  <div
                    key={sub.id}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-3 text-sm"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  >
                    <div>
                      <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>{sub.code}</span>{' '}
                      <span style={{ color: 'var(--text-secondary)' }}>— {sub.name}</span>
                      <span className="ml-2 text-xs" style={{ color: 'var(--text-secondary)' }}>
                        ({sub.credits} cr · {sub.subjectType})
                      </span>
                    </div>
                    <button
                      type="button"
                      onClick={() =>
                        void handleAction(
                          () =>
                            apiRequest(`/admin/subjects/${sub.id}`, {
                              method: 'PATCH',
                              body: JSON.stringify({ active: !sub.active }),
                            }),
                          `Subject ${sub.code} updated.`,
                        )
                      }
                      className="rounded-lg border px-2.5 py-1 text-xs font-medium"
                      style={{
                        borderColor: 'var(--border-subtle)',
                        color: sub.active ? 'var(--status-success)' : 'var(--status-warning)',
                      }}
                    >
                      {sub.active ? 'Active' : 'Inactive'}
                    </button>
                  </div>
                ))}
              </div>
              <PaginationBar
                page={subjectPage}
                totalPages={subjectMeta.totalPages}
                totalElements={subjectMeta.totalElements}
                onPageChange={setSubjectPage}
              />
            </div>
          </div>
        )}
      </div>
    </AuthenticatedShell>
  );
}
