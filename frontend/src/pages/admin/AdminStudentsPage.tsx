import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Eye, GraduationCap, Plus, RefreshCw, Search, X } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { PaginationBar } from '../../components/common/PaginationBar';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';

interface StudentDirectoryItem {
  id: string;
  usn: string;
  firstName: string;
  lastName: string;
  email: string;
  departmentCode: string | null;
  semesterNumber: number | null;
  sectionName: string | null;
  academicYearLabel: string | null;
  academicStatus: 'ACTIVE' | 'INACTIVE' | 'GRADUATED' | 'SUSPENDED';
  accountStatus: string | null;
}

interface EnrollmentHistory {
  id: string;
  departmentCode: string;
  academicYearLabel: string;
  semesterNumber: number;
  sectionName: string;
  enrolledOn: string;
  endedOn: string | null;
  active: boolean;
}

interface StudentDetail {
  id: string;
  usn: string;
  firstName: string;
  lastName: string;
  dateOfBirth: string;
  email: string;
  mobileNumber: string;
  academicStatus: 'ACTIVE' | 'INACTIVE' | 'GRADUATED' | 'SUSPENDED';
  userId: string | null;
  accountStatus: string | null;
  enrollments: EnrollmentHistory[];
}

interface SectionOption {
  id: string;
  departmentCode: string;
  semesterNumber: number;
  sectionName: string;
  active: boolean;
}

interface RegisterStudentResponse {
  studentId: string;
  userId: string;
  usn: string;
  devActivationToken: string;
}

export function AdminStudentsPage() {
  const { user } = useAuth();
  const [students, setStudents] = useState<StudentDirectoryItem[]>([]);
  const [sections, setSections] = useState<SectionOption[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [search, setSearch] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [showRegister, setShowRegister] = useState(false);
  const [regUsn, setRegUsn] = useState('');
  const [regFirst, setRegFirst] = useState('');
  const [regLast, setRegLast] = useState('');
  const [regDob, setRegDob] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [regMobile, setRegMobile] = useState('');
  const [regSectionId, setRegSectionId] = useState('');

  const [selectedStudent, setSelectedStudent] = useState<StudentDetail | null>(null);

  const loadStudents = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(page), size: '15' });
      if (search.trim()) params.set('search', search.trim());
      if (departmentFilter.trim()) params.set('departmentCode', departmentFilter.trim());
      if (statusFilter) params.set('academicStatus', statusFilter);

      const [res, secList] = await Promise.all([
        apiRequest<PageResponse<StudentDirectoryItem>>(`/admin/students?${params.toString()}`),
        apiRequest<SectionOption[]>('/admin/sections'),
      ]);
      setStudents(res.content);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
      const activeSections = secList.filter((s) => s.active);
      setSections(activeSections);
      if (!regSectionId && activeSections.length > 0) setRegSectionId(activeSections[0].id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load student directory.');
    } finally {
      setLoading(false);
    }
  }, [page, search, departmentFilter, statusFilter, regSectionId]);

  useEffect(() => {
    void loadStudents();
  }, [loadStudents]);

  const onRegister = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);
    try {
      const res = await apiRequest<RegisterStudentResponse>('/admin/students', {
        method: 'POST',
        body: JSON.stringify({
          usn: regUsn,
          firstName: regFirst,
          lastName: regLast,
          dateOfBirth: regDob,
          email: regEmail,
          mobileNumber: regMobile,
          sectionId: regSectionId,
        }),
      });
      setFeedback(`Registered ${res.usn}. Dev activation token: ${res.devActivationToken}`);
      setRegUsn('');
      setRegFirst('');
      setRegLast('');
      setRegDob('');
      setRegEmail('');
      setRegMobile('');
      setShowRegister(false);
      await loadStudents();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Student registration failed.');
    }
  };

  const openDetail = async (id: string) => {
    try {
      const detail = await apiRequest<StudentDetail>(`/admin/students/${id}`);
      setSelectedStudent(detail);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load student details.');
    }
  };

  const toggleStatus = async (student: StudentDetail) => {
    const nextStatus = student.academicStatus === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    try {
      const updated = await apiRequest<StudentDetail>(`/admin/students/${student.id}`, {
        method: 'PATCH',
        body: JSON.stringify({ academicStatus: nextStatus }),
      });
      setSelectedStudent(updated);
      setFeedback(`Updated ${updated.usn} status to ${updated.academicStatus}.`);
      await loadStudents();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Status update failed.');
    }
  };

  const inputStyle = {
    backgroundColor: 'var(--bg-main)',
    borderColor: 'var(--border-subtle)',
    color: 'var(--text-primary)',
  };

  return (
    <AuthenticatedShell
      roleTitle="Student Directory"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <GraduationCap className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              Student Directory ({totalElements})
            </h2>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => void loadStudents()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
            <button
              type="button"
              onClick={() => setShowRegister((prev) => !prev)}
              className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold text-white"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              <Plus className="h-3.5 w-3.5" /> Register Student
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
                Individual Student Registration
              </h3>
              <button type="button" onClick={() => setShowRegister(false)} aria-label="Close registration form">
                <X className="h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
              </button>
            </div>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
              <input required placeholder="USN (e.g. 1XX26CS025)" value={regUsn} onChange={(e) => setRegUsn(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required placeholder="First Name" value={regFirst} onChange={(e) => setRegFirst(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required placeholder="Last Name" value={regLast} onChange={(e) => setRegLast(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required type="date" value={regDob} onChange={(e) => setRegDob(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required type="email" placeholder="Email" value={regEmail} onChange={(e) => setRegEmail(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <input required placeholder="Mobile (+91...)" value={regMobile} onChange={(e) => setRegMobile(e.target.value)} className="rounded-xl border px-3 py-2 text-sm" style={inputStyle} />
              <select required value={regSectionId} onChange={(e) => setRegSectionId(e.target.value)} className="rounded-xl border px-3 py-2 text-sm sm:col-span-2 lg:col-span-3" style={inputStyle}>
                {sections.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.departmentCode} · Semester {s.semesterNumber} · Section {s.sectionName}
                  </option>
                ))}
              </select>
            </div>
            <button
              type="submit"
              className="rounded-xl px-4 py-2 text-xs font-semibold text-white"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              Create Student & Pending Account
            </button>
          </form>
        )}

        <div className="bento-card p-5 space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <label className="relative flex items-center">
              <Search className="absolute left-3 h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
              <input
                placeholder="Search USN or name..."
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
            <select
              value={statusFilter}
              onChange={(e) => {
                setPage(0);
                setStatusFilter(e.target.value);
              }}
              className="rounded-xl border px-3 py-2 text-sm"
              style={inputStyle}
            >
              <option value="">All Academic Statuses</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="INACTIVE">INACTIVE</option>
              <option value="GRADUATED">GRADUATED</option>
              <option value="SUSPENDED">SUSPENDED</option>
            </select>
          </div>

          {loading ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Loading students...</p>
          ) : students.length === 0 ? (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No matching students found.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b text-xs" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                    <th className="py-2 pr-4">USN</th>
                    <th className="py-2 pr-4">Name</th>
                    <th className="py-2 pr-4">Enrollment</th>
                    <th className="py-2 pr-4">Academic</th>
                    <th className="py-2 pr-4">Account</th>
                    <th className="py-2">Details</th>
                  </tr>
                </thead>
                <tbody>
                  {students.map((st) => (
                    <tr key={st.id} className="border-b" style={{ borderColor: 'var(--border-subtle)' }}>
                      <td className="py-2.5 pr-4 font-semibold" style={{ color: 'var(--text-primary)' }}>{st.usn}</td>
                      <td className="py-2.5 pr-4" style={{ color: 'var(--text-primary)' }}>
                        {st.firstName} {st.lastName}
                      </td>
                      <td className="py-2.5 pr-4 text-xs" style={{ color: 'var(--text-secondary)' }}>
                        {st.departmentCode ? `${st.departmentCode} · Sem ${st.semesterNumber ?? '-'} · ${st.sectionName ?? '-'}` : 'Unassigned'}
                      </td>
                      <td className="py-2.5 pr-4 text-xs">{st.academicStatus}</td>
                      <td className="py-2.5 pr-4 text-xs">{st.accountStatus ?? 'NONE'}</td>
                      <td className="py-2.5">
                        <button
                          type="button"
                          onClick={() => void openDetail(st.id)}
                          className="inline-flex items-center gap-1 rounded-lg border px-2.5 py-1 text-xs font-medium"
                          style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                        >
                          <Eye className="h-3.5 w-3.5" /> View
                        </button>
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

        {selectedStudent && (
          <div className="bento-card p-5 space-y-3">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                {selectedStudent.usn} — {selectedStudent.firstName} {selectedStudent.lastName}
              </h3>
              <button type="button" onClick={() => setSelectedStudent(null)} aria-label="Close student details">
                <X className="h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
              </button>
            </div>
            <div className="grid grid-cols-1 gap-2 text-xs sm:grid-cols-3" style={{ color: 'var(--text-secondary)' }}>
              <span>Email: <strong style={{ color: 'var(--text-primary)' }}>{selectedStudent.email}</strong></span>
              <span>Mobile: <strong style={{ color: 'var(--text-primary)' }}>{selectedStudent.mobileNumber}</strong></span>
              <span>Account: <strong style={{ color: 'var(--text-primary)' }}>{selectedStudent.accountStatus ?? 'NONE'}</strong></span>
            </div>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => void toggleStatus(selectedStudent)}
                className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
                style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                {selectedStudent.academicStatus === 'ACTIVE' ? 'Deactivate Student' : 'Activate Student'}
              </button>
            </div>
          </div>
        )}
      </div>
    </AuthenticatedShell>
  );
}
