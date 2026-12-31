import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ThemeProvider } from '../context/ThemeContext';
import { AuthContext } from '../context/authContextValue';
import { StudentDashboardPage } from '../pages/student/StudentDashboardPage';
import { TeacherDashboardPage } from '../pages/teacher/TeacherDashboardPage';
import { AdminDashboardPage } from '../pages/admin/AdminDashboardPage';
import * as apiClient from '../services/apiClient';

function setViewportWidth(width: number) {
  Object.defineProperty(window, 'innerWidth', {
    writable: true,
    configurable: true,
    value: width,
  });
  window.dispatchEvent(new Event('resize'));
}

function renderWithProviders(ui: React.ReactElement, role: 'STUDENT' | 'TEACHER' | 'ADMIN', identifier: string) {
  const session = {
    userId: 'u-1',
    loginIdentifier: identifier,
    roles: [role],
    accountStatus: 'ACTIVE' as const,
    mustChangePassword: false,
    studentId: role === 'STUDENT' ? 's-1' : null,
    teacherId: role === 'TEACHER' ? 't-1' : null,
    preferredPalette: 'deep-teal',
    preferredTheme: 'light',
  };
  return render(
    <ThemeProvider>
      <AuthContext.Provider
        value={{
          user: session,
          loading: false,
          refreshUser: vi.fn().mockResolvedValue(undefined),
          login: vi.fn().mockResolvedValue(session),
          logout: vi.fn().mockResolvedValue(undefined),
          hasRole: (r) => r === role,
        }}
      >
        <MemoryRouter>{ui}</MemoryRouter>
      </AuthContext.Provider>
    </ThemeProvider>,
  );
}

describe('Mobile and Desktop Role Dashboards & Bottom Nav', () => {
  beforeEach(() => {
    vi.spyOn(apiClient, 'apiRequest').mockImplementation(async (path: string) => {
      if (path === '/notifications/unread-count') return { unreadCount: 0 };
      if (path === '/student/dashboard') {
        return {
          profile: {
            studentId: 's-1',
            usn: '1SI22CS001',
            fullName: 'Aarav Sharma',
            email: 'aarav@example.edu',
            mobileNumber: '9999999999',
            status: 'ACTIVE',
            activeEnrollment: {
              departmentCode: 'CSE',
              departmentName: 'Computer Science',
              academicYearLabel: '2026-27',
              semesterNumber: 4,
              sectionName: 'A',
              enrolledOn: '2026-08-01',
              active: true,
            },
            enrollmentHistory: [],
          },
          registeredSubjectsCount: 1,
          subjects: [
            {
              subjectCode: 'BCS401',
              subjectName: 'Analysis of Algorithms',
              credits: 4,
              subjectType: 'THEORY',
              lecturerName: 'Dr. Kavitha Rao',
              facultyId: 'FA101',
            },
          ],
        };
      }
      if (path === '/student/timetable/today') return { published: true, slots: [], nextClass: null };
      if (path === '/student/attendance/summary') {
        return {
          hasAttendance: true,
          overallPercentage: 91.5,
          totalPresent: 22,
          totalConductedSessions: 24,
          minimumThresholdPercentage: 85,
          hasSubjectShortage: false,
        };
      }
      if (path === '/student/marks/summary') {
        return {
          hasPublishedMarks: true,
          publishedAssessmentsCount: 2,
          scoredAssessmentsCount: 2,
          absentAssessmentsCount: 0,
          overallAveragePercentage: 86.0,
        };
      }
      if (path === '/teacher/dashboard') {
        return {
          profile: {
            teacherId: 't-1',
            facultyId: 'FA101',
            fullName: 'Dr. Kavitha Rao',
            email: 'kavitha@example.edu',
            mobileNumber: '9999999998',
            departmentCode: 'CSE',
            departmentName: 'Computer Science',
            designation: 'Associate Professor',
            status: 'ACTIVE',
          },
          assignedSubjectsCount: 2,
          assignedSectionsCount: 2,
          distinctAssignedStudentsCount: 120,
          assignments: [
            {
              assignmentId: 'a-1',
              subjectCode: 'BCS401',
              subjectName: 'Analysis of Algorithms',
              credits: 4,
              departmentCode: 'CSE',
              academicYearLabel: '2026-27',
              semesterNumber: 4,
              sectionId: 'sec-1',
              sectionName: 'A',
            },
          ],
        };
      }
      if (path === '/teacher/timetable/today') return { slots: [], nextClass: null };
      if (path === '/admin/dashboard') {
        return {
          totalStudents: 120,
          activeStudents: 118,
          totalTeachers: 16,
          activeDepartments: 3,
          totalSubjects: 24,
          pendingActivations: 4,
          activeUserAccounts: 130,
          disabledUserAccounts: 1,
          recentRegistrations7Days: 12,
          studentsByDepartment: [{ label: 'CSE', count: 60 }],
          studentsBySemester: [{ label: 'Sem 4', count: 60 }],
          accountsByStatus: [{ label: 'ACTIVE', count: 130 }],
        };
      }
      return {};
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
    setViewportWidth(1280);
  });

  it('renders dedicated MobileStudentDashboard and 5-tab student bottom nav on mobile (390px)', async () => {
    setViewportWidth(390);
    renderWithProviders(<StudentDashboardPage />, 'STUDENT', '1SI22CS001');

    await waitFor(() => {
      expect(screen.getByTestId('mobile-student-dashboard')).toBeInTheDocument();
    });
    expect(screen.queryByTestId('desktop-student-dashboard')).not.toBeInTheDocument();

    const bottomNav = screen.getByRole('navigation', { name: /student portal mobile bottom navigation/i });
    expect(bottomNav).toHaveTextContent('Home');
    expect(bottomNav).toHaveTextContent('Timetable');
    expect(bottomNav).toHaveTextContent('Attendance');
    expect(bottomNav).toHaveTextContent('Marks');
    expect(bottomNav).toHaveTextContent('Profile');
  });

  it('renders DesktopStudentDashboard on desktop (1440px)', async () => {
    setViewportWidth(1440);
    renderWithProviders(<StudentDashboardPage />, 'STUDENT', '1SI22CS001');

    await waitFor(() => {
      expect(screen.getByTestId('desktop-student-dashboard')).toBeInTheDocument();
    });
    expect(screen.queryByTestId('mobile-student-dashboard')).not.toBeInTheDocument();
  });

  it('renders MobileFacultyDashboard and Teacher bottom nav on mobile (390px) and DesktopFacultyDashboard on 1440px', async () => {
    setViewportWidth(390);
    const { unmount } = renderWithProviders(<TeacherDashboardPage />, 'TEACHER', 'FA101');
    await waitFor(() => {
      expect(screen.getByTestId('mobile-faculty-dashboard')).toBeInTheDocument();
    });
    const bottomNav = screen.getByRole('navigation', { name: /teacher portal mobile bottom navigation/i });
    expect(bottomNav).toHaveTextContent('Home');
    expect(bottomNav).toHaveTextContent('Classes');
    expect(bottomNav).toHaveTextContent('Attendance');
    expect(bottomNav).toHaveTextContent('Marks');
    expect(bottomNav).toHaveTextContent('More');
    unmount();

    setViewportWidth(1440);
    renderWithProviders(<TeacherDashboardPage />, 'TEACHER', 'FA101');
    await waitFor(() => {
      expect(screen.getByTestId('desktop-faculty-dashboard')).toBeInTheDocument();
    });
  });

  it('renders MobileAdminDashboard and Admin bottom nav on mobile (390px) and DesktopAdminDashboard on 1440px', async () => {
    setViewportWidth(390);
    const { unmount } = renderWithProviders(<AdminDashboardPage />, 'ADMIN', 'ADMIN01');
    await waitFor(() => {
      expect(screen.getByTestId('mobile-admin-dashboard')).toBeInTheDocument();
    });
    const bottomNav = screen.getByRole('navigation', { name: /administrator portal mobile bottom navigation/i });
    expect(bottomNav).toHaveTextContent('Home');
    expect(bottomNav).toHaveTextContent('People');
    expect(bottomNav).toHaveTextContent('Academics');
    expect(bottomNav).toHaveTextContent('Approvals');
    expect(bottomNav).toHaveTextContent('More');
    unmount();

    setViewportWidth(1440);
    renderWithProviders(<AdminDashboardPage />, 'ADMIN', 'ADMIN01');
    await waitFor(() => {
      expect(screen.getByTestId('desktop-admin-dashboard')).toBeInTheDocument();
    });
  });
});
