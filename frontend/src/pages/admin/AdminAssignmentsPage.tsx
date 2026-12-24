import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { ClipboardList, Plus, RefreshCw, XCircle } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';

interface FacultyAssignmentDto {
  id: string;
  teacherId: string;
  facultyId: string;
  teacherName: string;
  subjectId: string;
  subjectCode: string;
  subjectName: string;
  departmentCode: string;
  academicYearLabel: string;
  semesterNumber: number;
  sectionId: string;
  sectionName: string;
  effectiveFrom: string;
  effectiveTo: string | null;
  active: boolean;
}

interface TeacherOption {
  id: string;
  facultyId: string;
  firstName: string;
  lastName: string;
  teacherStatus: string;
}

interface SubjectOption {
  id: string;
  code: string;
  name: string;
  active: boolean;
}

interface SectionOption {
  id: string;
  departmentCode: string;
  semesterNumber: number;
  sectionName: string;
  active: boolean;
}

export function AdminAssignmentsPage() {
  const { user } = useAuth();
  const [assignments, setAssignments] = useState<FacultyAssignmentDto[]>([]);
  const [teachers, setTeachers] = useState<TeacherOption[]>([]);
  const [subjects, setSubjects] = useState<SubjectOption[]>([]);
  const [sections, setSections] = useState<SectionOption[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [teacherId, setTeacherId] = useState('');
  const [subjectId, setSubjectId] = useState('');
  const [sectionId, setSectionId] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '15' });
      if (departmentFilter.trim()) params.set('departmentCode', departmentFilter.trim());

      const [assignPage, teacherPage, subjectPage, secList] = await Promise.all([
        apiRequest<PageResponse<FacultyAssignmentDto>>(`/admin/faculty-assignments?${params.toString()}`),
        apiRequest<PageResponse<TeacherOption>>('/admin/teachers?page=0&size=50'),
        apiRequest<PageResponse<SubjectOption>>('/admin/subjects?page=0&size=50'),
        apiRequest<SectionOption[]>('/admin/sections'),
      ]);
      setAssignments(assignPage.content);
      setTotalPages(assignPage.totalPages);
      setTotalElements(assignPage.totalElements);

      const activeTeachers = teacherPage.content.filter((t) => t.teacherStatus === 'ACTIVE');
      const activeSubjects = subjectPage.content.filter((s) => s.active);
      const activeSections = secList.filter((s) => s.active);

      setTeachers(activeTeachers);
      setSubjects(activeSubjects);
      setSections(activeSections);

      if (!teacherId && activeTeachers.length > 0) setTeacherId(activeTeachers[0].id);
      if (!subjectId && activeSubjects.length > 0) setSubjectId(activeSubjects[0].id);
      if (!sectionId && activeSections.length > 0) setSectionId(activeSections[0].id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load faculty assignments.');
    } finally {
      setLoading(false);
    }
  }, [page, departmentFilter, teacherId, subjectId, sectionId]);

  useEffect(() => {
    void load();
  }, [load]);

  const onCreate = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);
    try {
      await apiRequest('/admin/faculty-assignments', {
        method: 'POST',
        body: JSON.stringify({ teacherId, subjectId, sectionId }),
      });
      setFeedback('Faculty assignment created.');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create assignment.');
    }
  };

  const onDeactivate = async (id: string) => {
    setError(null);
    setFeedback(null);
    try {
      await apiRequest(`/admin/faculty-assignments/${id}/deactivate`, { method: 'PATCH' });
      setFeedback('Assignment deactivated while preserving history.');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to deactivate assignment.');
    }
  };

  const inputStyle = {
    backgroundColor: 'var(--bg-main)',
    borderColor: 'var(--border-subtle)',
    color: 'var(--text-primary)',
  };

  return (
    <AuthenticatedShell
      roleTitle="Faculty Assignments"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <ClipboardList className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Faculty Subject & Section Assignments ({totalElements})
            </h2>
          </div>
          <button
            type="button"
            onClick={() => void load()}
            className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-medium"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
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

        <form onSubmit={(e) => void onCreate(e)} className="bento-card p-5 space-y-3">
          <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
            Assign Lecturer to Subject & Section
          </h3>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <select required value={teacherId} onChange={(e) => setTeacherId(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle}>
              {teachers.map((t) => (
                <option key={t.id} value={t.id}>{t.facultyId} — {t.firstName} {t.lastName}</option>
              ))}
            </select>
            <select required value={subjectId} onChange={(e) => setSubjectId(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle}>
              {subjects.map((s) => (
                <option key={s.id} value={s.id}>{s.code} — {s.name}</option>
              ))}
            </select>
            <select required value={sectionId} onChange={(e) => setSectionId(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle}>
              {sections.map((sec) => (
                <option key={sec.id} value={sec.id}>
                  {sec.departmentCode} · Sem {sec.semesterNumber} · Sec {sec.sectionName}
                </option>
              ))}
            </select>
          </div>
          <button
            type="submit"
            disabled={!teacherId || !subjectId || !sectionId}
            className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
            style={{ backgroundColor: 'var(--brand-primary)' }}
          >
            <Plus className="h-3.5 w-3.5" /> Create Assignment
          </button>
        </form>

        <div className="bento-card p-5 space-y-4">
          <input
            placeholder="Filter by department code (e.g. CSE)"
            value={departmentFilter}
            onChange={(e) => {
              setPage(0);
              setDepartmentFilter(e.target.value);
            }}
            className="w-full sm:w-64 rounded-xl border px-3 py-2 text-sm"
            style={inputStyle}
          />

          {loading ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading assignments...</p>
          ) : assignments.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No faculty assignments found.</p>
          ) : (
            <div className="space-y-2">
              {assignments.map((a) => (
                <div
                  key={a.id}
                  className="flex flex-wrap items-center justify-between gap-3 rounded-xl border p-3 text-sm"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <div>
                    <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                      {a.facultyId} ({a.teacherName}) → {a.subjectCode} — {a.subjectName}
                    </p>
                    <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                      {a.departmentCode} · {a.academicYearLabel} · Sem {a.semesterNumber} · Section {a.sectionName} · Effective {a.effectiveFrom}
                    </p>
                  </div>
                  {a.active ? (
                    <button
                      type="button"
                      onClick={() => void onDeactivate(a.id)}
                      className="inline-flex items-center gap-1 rounded-lg border px-2.5 py-1 text-xs font-medium"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-error)' }}
                    >
                      <XCircle className="h-3.5 w-3.5" /> End Assignment
                    </button>
                  ) : (
                    <span className="text-xs" style={{ color: 'var(--text-secondary)' }}>Ended {a.effectiveTo}</span>
                  )}
                </div>
              ))}
            </div>
          )}

          <PaginationBar
            page={page}
            totalPages={totalPages}
            totalElements={totalElements}
            onPageChange={setPage}
          />
        </div>
      </div>
    </AuthenticatedShell>
  );
}
