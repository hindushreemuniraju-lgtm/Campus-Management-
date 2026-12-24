import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { KeyRound, Plus, RefreshCw, Search, Users, X } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';

interface TeacherDirectoryItem {
  id: string;
  facultyId: string;
  firstName: string;
  lastName: string;
  email: string;
  mobileNumber: string;
  departmentCode: string;
  designation: string;
  teacherStatus: 'ACTIVE' | 'ON_LEAVE' | 'INACTIVE';
  userId: string | null;
  accountStatus: string | null;
}

interface DepartmentOption {
  id: string;
  code: string;
  name: string;
  active: boolean;
}

interface RegisterTeacherResponse {
  teacherId: string;
  userId: string;
  facultyId: string;
  devActivationToken: string;
}

interface ActivationTokenResponse {
  userId: string;
  loginIdentifier: string;
  devActivationToken: string;
}

export function AdminTeachersPage() {
  const { user } = useAuth();
  const [teachers, setTeachers] = useState<TeacherDirectoryItem[]>([]);
  const [departments, setDepartments] = useState<DepartmentOption[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [search, setSearch] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [showRegister, setShowRegister] = useState(false);
  const [facultyId, setFacultyId] = useState('');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [email, setEmail] = useState('');
  const [mobileNumber, setMobileNumber] = useState('');
  const [departmentCode, setDepartmentCode] = useState('');
  const [designation, setDesignation] = useState('Assistant Professor');

  const loadTeachers = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '15' });
      if (search.trim()) params.set('search', search.trim());
      if (departmentFilter.trim()) params.set('departmentCode', departmentFilter.trim());

      const [res, deptPage] = await Promise.all([
        apiRequest<PageResponse<TeacherDirectoryItem>>(`/admin/teachers?${params.toString()}`),
        apiRequest<PageResponse<DepartmentOption>>('/admin/departments?page=0&size=50'),
      ]);
      setTeachers(res.content);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
      const activeDepts = deptPage.content.filter((d) => d.active);
      setDepartments(activeDepts);
      if (!departmentCode && activeDepts.length > 0) setDepartmentCode(activeDepts[0].code);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load teacher directory.');
    } finally {
      setLoading(false);
    }
  }, [page, search, departmentFilter, departmentCode]);

  useEffect(() => {
    void loadTeachers();
  }, [loadTeachers]);

  const onRegister = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);
    try {
      const res = await apiRequest<RegisterTeacherResponse>('/admin/teachers', {
        method: 'POST',
        body: JSON.stringify({
          facultyId,
          firstName,
          lastName,
          email,
          mobileNumber,
          departmentCode,
          designation,
        }),
      });
      setFeedback(`Registered ${res.facultyId}. Dev activation token: ${res.devActivationToken}`);
      setFacultyId('');
      setFirstName('');
      setLastName('');
      setEmail('');
      setMobileNumber('');
      setShowRegister(false);
      await loadTeachers();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Teacher registration failed.');
    }
  };

  const toggleTeacherStatus = async (t: TeacherDirectoryItem) => {
    const nextStatus = t.teacherStatus === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    try {
      await apiRequest(`/admin/teachers/${t.id}`, {
        method: 'PATCH',
        body: JSON.stringify({ teacherStatus: nextStatus }),
      });
      setFeedback(`Teacher ${t.facultyId} status updated to ${nextStatus}.`);
      await loadTeachers();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update teacher.');
    }
  };

  const issueActivation = async (userId: string) => {
    try {
      const res = await apiRequest<ActivationTokenResponse>(`/admin/accounts/${userId}/activation-token`, {
        method: 'POST',
      });
      setFeedback(`Activation token issued for ${res.loginIdentifier}: ${res.devActivationToken}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to issue activation token.');
    }
  };

  const inputStyle = {
    backgroundColor: 'var(--bg-main)',
    borderColor: 'var(--border-subtle)',
    color: 'var(--text-primary)',
  };

  return (
    <AuthenticatedShell
      roleTitle="Teacher Directory"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Users className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Teacher Directory ({totalElements})
            </h2>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => void loadTeachers()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
            <button
              type="button"
              onClick={() => setShowRegister((p) => !p)}
              className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold text-white"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              <Plus className="h-3.5 w-3.5" /> Register Teacher
            </button>
          </div>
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

        {showRegister && (
          <form onSubmit={(e) => void onRegister(e)} className="bento-card p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Register Faculty Member
              </h3>
              <button type="button" onClick={() => setShowRegister(false)} aria-label="Close teacher form">
                <X className="h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
              </button>
            </div>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
              <input required placeholder="Faculty ID (e.g. FAC101)" value={facultyId} onChange={(e) => setFacultyId(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required placeholder="First Name" value={firstName} onChange={(e) => setFirstName(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required placeholder="Last Name" value={lastName} onChange={(e) => setLastName(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required type="email" placeholder="Email" value={email} onChange={(e) => setEmail(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required placeholder="Mobile (+91...)" value={mobileNumber} onChange={(e) => setMobileNumber(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <select required value={departmentCode} onChange={(e) => setDepartmentCode(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle}>
                {departments.map((d) => (
                  <option key={d.id} value={d.code}>{d.code} — {d.name}</option>
                ))}
              </select>
              <input required placeholder="Designation" value={designation} onChange={(e) => setDesignation(e.target.value)} className="rounded-xl border px-3 py-2 text-sm sm:col-span-2 lg:col-span-3" style={inputStyle} />
            </div>
            <button
              type="submit"
              className="rounded-xl px-4 py-2 text-xs font-semibold text-white"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              Register Teacher & Pending Account
            </button>
          </form>
        )}

        <div className="bento-card p-5 space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <label className="relative flex items-center">
              <Search className="absolute left-3 h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
              <input
                placeholder="Search faculty ID or name..."
                value={search}
                onChange={(e) => {
                  setPage(0);
                  setSearch(e.target.value);
                }}
                className="w-full rounded-xl border pl-9 pr-3 py-2 text-sm"
                style={inputStyle}
              />
            </label>
            <input
              placeholder="Filter department (e.g. CSE)"
              value={departmentFilter}
              onChange={(e) => {
                setPage(0);
                setDepartmentFilter(e.target.value);
              }}
              className="rounded-xl border px-3 py-2 text-sm"
              style={inputStyle}
            />
          </div>

          {loading ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading teachers...</p>
          ) : teachers.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No matching teachers found.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b text-xs" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                    <th className="py-2 pr-4">Faculty ID</th>
                    <th className="py-2 pr-4">Name</th>
                    <th className="py-2 pr-4">Dept & Role</th>
                    <th className="py-2 pr-4">Status</th>
                    <th className="py-2 pr-4">Account</th>
                    <th className="py-2">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {teachers.map((t) => (
                    <tr key={t.id} className="border-b" style={{ borderColor: 'var(--border-subtle)' }}>
                      <td className="py-2.5 pr-4 font-semibold" style={{ color: 'var(--text-primary)' }}>{t.facultyId}</td>
                      <td className="py-2.5 pr-4" style={{ color: 'var(--text-primary)' }}>
                        {t.firstName} {t.lastName}
                      </td>
                      <td className="py-2.5 pr-4 text-xs" style={{ color: 'var(--text-secondary)' }}>
                        {t.departmentCode} · {t.designation}
                      </td>
                      <td className="py-2.5 pr-4 text-xs">{t.teacherStatus}</td>
                      <td className="py-2.5 pr-4 text-xs">{t.accountStatus ?? 'NONE'}</td>
                      <td className="py-2.5 flex flex-wrap gap-2">
                        <button
                          type="button"
                          onClick={() => void toggleTeacherStatus(t)}
                          className="rounded-lg border px-2.5 py-1 text-xs font-medium"
                          style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                        >
                          {t.teacherStatus === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                        </button>
                        {t.userId && (
                          <button
                            type="button"
                            onClick={() => void issueActivation(t.userId!)}
                            className="inline-flex items-center gap-1 rounded-lg border px-2.5 py-1 text-xs font-medium"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                          >
                            <KeyRound className="h-3 w-3" /> Token
                          </button>
                        )}
                      </td>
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
      </div>
    </AuthenticatedShell>
  );
}
