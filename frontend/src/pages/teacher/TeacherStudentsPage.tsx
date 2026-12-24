import { useCallback, useEffect, useState } from 'react';
import { Search, Users } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';

interface AssignedStudentView {
  studentId: string;
  usn: string;
  fullName: string;
  email: string;
}

export function TeacherStudentsPage() {
  const { user } = useAuth();
  const [students, setStudents] = useState<AssignedStudentView[]>([]);
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '20' });
      if (search.trim()) params.set('search', search.trim());
      const res = await apiRequest<PageResponse<AssignedStudentView>>(`/teacher/students?${params.toString()}`);
      setStudents(res.content);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load assigned students.');
    } finally {
      setLoading(false);
    }
  }, [page, search]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <AuthenticatedShell
      roleTitle="Assigned Students"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="bento-card p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Users className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Assigned Students ({totalElements})
            </h2>
          </div>
          <label className="relative flex items-center w-full sm:w-64">
            <Search className="absolute left-3 h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
            <input
              placeholder="Search USN or name..."
              value={search}
              onChange={(e) => {
                setPage(0);
                setSearch(e.target.value);
              }}
              className="w-full rounded-xl border pl-9 pr-3 py-2 text-sm"
              style={{
                backgroundColor: 'var(--bg-main)',
                borderColor: 'var(--border-subtle)',
                color: 'var(--text-primary)',
              }}
            />
          </label>
        </div>

        {loading && <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading...</p>}
        {error && <p role="alert" className="text-sm" style={{ color: 'var(--status-error)' }}>{error}</p>}
        {!loading && !error && students.length === 0 && (
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            No students found in your assigned sections.
          </p>
        )}

        {students.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b text-xs" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                  <th className="py-2 pr-4">USN</th>
                  <th className="py-2 pr-4">Student Name</th>
                  <th className="py-2">Email</th>
                </tr>
              </thead>
              <tbody>
                {students.map((st) => (
                  <tr key={st.studentId} className="border-b" style={{ borderColor: 'var(--border-subtle)' }}>
                    <td className="py-2.5 pr-4 font-semibold" style={{ color: 'var(--text-primary)' }}>{st.usn}</td>
                    <td className="py-2.5 pr-4" style={{ color: 'var(--text-primary)' }}>{st.fullName}</td>
                    <td className="py-2.5 text-xs" style={{ color: 'var(--text-secondary)' }}>{st.email}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <PaginationBar
          page={page}
          totalPages={totalPages}
          totalElements={totalElements}
          onPageChange={setPage}
        />
      </div>
    </AuthenticatedShell>
  );
}
