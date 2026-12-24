import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { TeacherAttendancePage } from '../pages/teacher/TeacherAttendancePage';
import { TeacherAttendanceRegisterPage } from '../pages/teacher/TeacherAttendanceRegisterPage';
import { StudentAttendancePage } from '../pages/student/StudentAttendancePage';
import { AdminAttendancePage } from '../pages/admin/AdminAttendancePage';

describe('SmartCampus Phase 7 Attendance UI', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('renders TeacherAttendancePage with eligible classes', async () => {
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
              data: { userId: 'u-1', loginIdentifier: 'FAC101', roles: ['TEACHER'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/teacher/attendance/eligible-classes')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: [
                {
                  timetableEntryId: 'e-1',
                  timetableVersionId: 'v-1',
                  classDate: '2026-08-03',
                  dayOfWeek: 'MONDAY',
                  periodNumber: 1,
                  periodLabel: 'Period 1',
                  startTime: '09:00:00',
                  endTime: '10:00:00',
                  departmentCode: 'CSE',
                  semesterNumber: 3,
                  sectionName: 'A',
                  subjectCode: 'CS301',
                  subjectName: 'Data Structures',
                  classroomCode: 'C-301',
                  enrolledStudentCount: 2,
                  existingSessionId: null,
                  existingStatus: null,
                },
              ],
            }),
          });
        }
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({ success: true, data: { content: [], totalPages: 0, totalElements: 0, number: 0, size: 10 } }),
        });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/teacher/attendance']}>
            <TeacherAttendancePage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/CS301 — Data Structures/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Open Attendance Register/i })).toBeInTheDocument();
  });

  it('supports Mark All Present, filtered search preserving selections, and atomic submit in TeacherAttendanceRegisterPage', async () => {
    let submitted = false;
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = init?.method ?? 'GET';
        if (url.includes('/auth/me')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { userId: 'u-1', loginIdentifier: 'FAC101', roles: ['TEACHER'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 'csrf' } }) });
        }
        if (url.includes('/submit') && method === 'POST') {
          submitted = true;
        }
        if (url.includes('/teacher/attendance/sessions/s-1')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                session: {
                  id: 's-1',
                  timetableEntryId: 'e-1',
                  classDate: '2026-08-03',
                  academicYearLabel: '2026-27',
                  departmentCode: 'CSE',
                  semesterNumber: 3,
                  sectionName: 'A',
                  subjectCode: 'CS301',
                  subjectName: 'Data Structures',
                  lecturerName: 'Dr. Asha Rao',
                  facultyId: 'FAC101',
                  startTime: '09:00:00',
                  endTime: '10:00:00',
                  sessionStatus: submitted ? 'SUBMITTED' : 'DRAFT',
                  originalSubmittedAt: submitted ? '2026-08-03T04:00:00Z' : null,
                  correctionDeadlineAt: submitted ? '2026-08-04T04:00:00Z' : null,
                  submittedBy: submitted ? 'FAC101' : null,
                  version: 0,
                  totalStudents: 2,
                  presentCount: submitted ? 2 : 0,
                  absentCount: 0,
                  unmarkedCount: submitted ? 0 : 2,
                },
                roster: [
                  { recordId: 'r-1', studentId: 'st-1', usn: '1XX26CS001', studentName: 'Rahul Kumar', originalStatus: submitted ? 'PRESENT' : null, currentStatus: submitted ? 'PRESENT' : null, originalMarkedAt: null },
                  { recordId: 'r-2', studentId: 'st-2', usn: '1XX26CS002', studentName: 'Ananya Sharma', originalStatus: submitted ? 'PRESENT' : null, currentStatus: submitted ? 'PRESENT' : null, originalMarkedAt: null },
                ],
              },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/teacher/attendance/session/s-1']}>
            <Routes>
              <Route path="/teacher/attendance/session/:id" element={<TeacherAttendanceRegisterPage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/1XX26CS001/i)).toBeInTheDocument();

    // Filter to Rahul only, then Mark All Present (Full Roster)
    fireEvent.change(screen.getByPlaceholderText(/Filter by USN or student name/i), { target: { value: 'Rahul' } });
    expect(screen.queryByText(/Ananya Sharma/i)).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Mark All Present \(Full Roster\)/i }));

    fireEvent.click(screen.getByRole('button', { name: /Review & Submit/i }));
    fireEvent.click(screen.getByRole('button', { name: /Confirm & Submit/i }));

    expect(await screen.findByText(/read-only in Phase 7/i)).toBeInTheDocument();
  });

  it('renders StudentAttendancePage empty state and AdminAttendancePage report', async () => {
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
              data: { userId: 'u-1', loginIdentifier: '1XX26CS001', roles: ['STUDENT', 'ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/student/attendance/summary')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { hasAttendance: false, totalConductedSessions: 0, totalPresent: 0, totalAbsent: 0, overallPercentage: 0, minimumThresholdPercentage: 85, belowThreshold: false, subjects: [], recentRecords: [] },
            }),
          });
        }
        if (url.includes('/admin/attendance/overview')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { submittedSessions: 1, draftSessions: 0, totalSubmittedStudentMarks: 2, lowAttendanceStudentsCount: 0, minimumThresholdPercentage: 85, byDepartment: [] },
            }),
          });
        }
        if (url.includes('/admin/attendance/reports')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: [{ studentId: 'st-1', usn: '1XX26CS001', studentName: 'Rahul Kumar', totalSessions: 2, presentSessions: 2, absentSessions: 0, percentage: 100, belowThreshold: false }],
            }),
          });
        }
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({ success: true, data: { content: [], totalPages: 0, totalElements: 0, number: 0, size: 15 } }),
        });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/student/attendance']}>
            <StudentAttendancePage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/No attendance recorded/i)).toBeInTheDocument();

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/attendance']}>
            <AdminAttendancePage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/1XX26CS001/i)).toBeInTheDocument();
  });

  it('displays VTU 85% subject shortage warning and recovery calculator without concealing subject shortage', async () => {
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
              data: { userId: 'u-1', loginIdentifier: '1XX26CS001', roles: ['STUDENT'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/student/attendance/summary')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                hasAttendance: true,
                totalConductedSessions: 40,
                totalPresent: 36,
                totalAbsent: 4,
                overallPercentage: 90,
                minimumThresholdPercentage: 85,
                belowThreshold: true,
                hasSubjectShortage: true,
                shortageSubjectsCount: 1,
                policyBand: 'ATTENDANCE_SHORTAGE',
                statusLabel: 'Attendance Shortage',
                additionalClassesNeeded: 0,
                skippableClasses: 2,
                subjects: [
                  {
                    subjectId: 'sub-1',
                    subjectCode: 'CS301',
                    subjectName: 'Java Programming',
                    totalSessions: 20,
                    presentSessions: 20,
                    absentSessions: 0,
                    percentage: 100,
                    belowThreshold: false,
                    policyBand: 'SAFE',
                    statusLabel: 'Safe',
                    additionalClassesNeeded: 0,
                    skippableClasses: 3,
                  },
                  {
                    subjectId: 'sub-2',
                    subjectCode: 'CS302',
                    subjectName: 'Operating Systems',
                    totalSessions: 20,
                    presentSessions: 16,
                    absentSessions: 4,
                    percentage: 80,
                    belowThreshold: true,
                    policyBand: 'ATTENDANCE_SHORTAGE',
                    statusLabel: 'Attendance Shortage',
                    additionalClassesNeeded: 7,
                    skippableClasses: 0,
                  },
                ],
                recentRecords: [],
              },
            }),
          });
        }
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({ success: true, data: { content: [], totalPages: 0, totalElements: 0, number: 0, size: 15 } }),
        });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/student/attendance']}>
            <StudentAttendancePage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/Attendance Shortage in 1 Subject\(s\)/i)).toBeInTheDocument();
    expect(screen.getByText(/Attend 7 additional consecutive class\(es\) to reach 85%/i)).toBeInTheDocument();
    expect(screen.getByText(/Attendance Recovery Calculator \(VTU 85%\)/i)).toBeInTheDocument();
  });
});
