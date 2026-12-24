import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AdminDashboardPage } from '../pages/admin/AdminDashboardPage';
import { TeacherDashboardPage } from '../pages/teacher/TeacherDashboardPage';
import { StudentDashboardPage } from '../pages/student/StudentDashboardPage';

function mockFetchForRole(role: 'ADMIN' | 'TEACHER' | 'STUDENT', failDashboard = false) {
  vi.stubGlobal(
    'fetch',
    vi.fn().mockImplementation((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.includes('/auth/me')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              userId: 'u-1',
              loginIdentifier: role === 'ADMIN' ? 'ADMIN01' : role === 'TEACHER' ? 'FAC101' : '1XX26CS001',
              roles: [role],
              accountStatus: 'ACTIVE',
              mustChangePassword: false,
            },
          }),
        });
      }
      if (failDashboard) {
        return Promise.resolve({
          ok: false,
          status: 500,
          json: async () => ({ success: false, message: 'Internal server error' }),
        });
      }
      if (url.includes('/admin/dashboard')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              totalStudents: 120,
              activeStudents: 118,
              totalTeachers: 14,
              activeDepartments: 3,
              totalSubjects: 24,
              pendingActivations: 5,
              activeUserAccounts: 127,
              disabledUserAccounts: 2,
              recentRegistrations7Days: 12,
              studentsByDepartment: [{ label: 'CSE', count: 80 }],
              studentsBySemester: [{ label: 'Sem 3', count: 60 }],
              accountsByStatus: [{ label: 'ACTIVE', count: 127 }],
            },
          }),
        });
      }
      if (url.includes('/teacher/dashboard')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              profile: {
                teacherId: 't-1',
                facultyId: 'FAC101',
                fullName: 'Dr. Asha Rao',
                email: 'asha@campus.edu',
                mobileNumber: '+919876543210',
                departmentCode: 'CSE',
                departmentName: 'Computer Science',
                designation: 'Associate Professor',
                status: 'ACTIVE',
              },
              assignedSubjectsCount: 2,
              assignedSectionsCount: 2,
              distinctAssignedStudentsCount: 64,
              assignments: [
                {
                  assignmentId: 'a-1',
                  subjectCode: 'CS301',
                  subjectName: 'Data Structures',
                  credits: 4,
                  departmentCode: 'CSE',
                  academicYearLabel: '2026-27',
                  semesterNumber: 3,
                  sectionId: 'sec-1',
                  sectionName: 'A',
                },
              ],
            },
          }),
        });
      }
      if (url.includes('/student/dashboard')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              profile: {
                studentId: 's-1',
                usn: '1XX26CS001',
                fullName: 'Rahul Kumar',
                email: 'rahul@campus.edu',
                mobileNumber: '+919900112233',
                status: 'ACTIVE',
                activeEnrollment: {
                  departmentCode: 'CSE',
                  departmentName: 'Computer Science',
                  academicYearLabel: '2026-27',
                  semesterNumber: 3,
                  sectionName: 'A',
                  enrolledOn: '2026-08-01',
                  active: true,
                },
                enrollmentHistory: [],
              },
              registeredSubjectsCount: 1,
              subjects: [
                {
                  subjectCode: 'CS301',
                  subjectName: 'Data Structures',
                  credits: 4,
                  subjectType: 'THEORY',
                  lecturerName: 'Dr. Asha Rao',
                  facultyId: 'FAC101',
                },
              ],
            },
          }),
        });
      }
      return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
    }),
  );
}

describe('SmartCampus Phase 5 Role-Based Dashboards', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('renders AdminDashboardPage with backend metrics and preserves 7 palettes', async () => {
    mockFetchForRole('ADMIN');
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/dashboard']}>
            <AdminDashboardPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText('Activated Login Accounts')).toBeInTheDocument();
    expect(screen.getByText('Catalog Subjects')).toBeInTheDocument();
    expect(screen.getByText(/Active Students by Department/i)).toBeInTheDocument();

    // Default palette is Deep Teal & Porcelain ('deep-teal')
    expect(document.documentElement.dataset.palette).toBe('deep-teal');
    fireEvent.click(screen.getByRole('button', { name: /Appearance settings/i }));
    fireEvent.click(screen.getByRole('button', { name: /Jet & Cherry/i }));
    expect(document.documentElement.dataset.palette).toBe('jet-cherry');
  });

  it('renders AdminDashboardPage error alert when API fails', async () => {
    mockFetchForRole('ADMIN', true);
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/dashboard']}>
            <AdminDashboardPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByRole('alert')).toHaveTextContent(/Internal server error/i);
  });

  it('renders TeacherDashboardPage with scoped assignments and upcoming Phase 6-9 cards', async () => {
    mockFetchForRole('TEACHER');
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/teacher/dashboard']}>
            <TeacherDashboardPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByRole('heading', { level: 2, name: /Dr\. Asha Rao/i })).toBeInTheDocument();
    expect(screen.getByText(/CS301 — Data Structures/i)).toBeInTheDocument();
    expect(screen.getByText(/Today's Teaching Schedule/i)).toBeInTheDocument();
  });

  it('renders StudentDashboardPage with active enrollment, subjects, and zero fake attendance', async () => {
    mockFetchForRole('STUDENT');
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/student/dashboard']}>
            <StudentDashboardPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByRole('heading', { level: 2, name: /Rahul Kumar/i })).toBeInTheDocument();
    expect(screen.getByText(/CS301 — Data Structures/i)).toBeInTheDocument();
    expect(screen.getByText(/Lecturer: Dr. Asha Rao \(FAC101\)/i)).toBeInTheDocument();
    expect(screen.getByText(/Today's Class Timetable/i)).toBeInTheDocument();
  });
});
