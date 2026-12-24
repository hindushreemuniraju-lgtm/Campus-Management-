import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AttendanceCorrectionCountdown } from '../components/attendance/AttendanceCorrectionCountdown';
import { StudentCorrectionsPage } from '../pages/student/StudentCorrectionsPage';
import { TeacherCorrectionsPage } from '../pages/teacher/TeacherCorrectionsPage';
import { AdminCorrectionsPage } from '../pages/admin/AdminCorrectionsPage';

describe('SmartCampus Phase 8 Attendance Corrections UI', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('renders active countdown and permanently locked state at deadline', () => {
    const { rerender } = render(
      <AttendanceCorrectionCountdown
        correctionDeadlineAt="2026-12-23T04:30:00Z"
        serverNow="2026-12-22T05:30:00Z"
        locked={false}
      />,
    );
    expect(screen.getByText(/23h 0m left/i)).toBeInTheDocument();

    rerender(
      <AttendanceCorrectionCountdown
        correctionDeadlineAt="2026-12-23T04:30:00Z"
        serverNow="2026-12-23T04:30:00Z"
        locked={true}
      />,
    );
    expect(screen.getByText(/Permanently Locked/i)).toBeInTheDocument();
  });

  it('renders StudentCorrectionsPage, TeacherCorrectionsPage approval dialog, and read-only AdminCorrectionsPage', async () => {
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
              data: { userId: 'u-1', loginIdentifier: 'FAC101', roles: ['STUDENT', 'TEACHER', 'ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/student/attendance/history')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [{ recordId: 'r-1', sessionId: 's-1', classDate: '2026-12-22', startTime: '09:00:00', endTime: '10:00:00', subjectCode: 'CS301', subjectName: 'DSA', lecturerName: 'Prof. Ananya', departmentCode: 'CSE', semesterNumber: 3, sectionName: 'A', status: 'ABSENT', originalSubmittedAt: '2026-12-22T04:30:00Z' }],
                totalPages: 1,
                totalElements: 1,
                number: 0,
                size: 20,
              },
            }),
          });
        }
        if (url.includes('/correction-requests')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [{
                  id: 'req-1',
                  attendanceRecordId: 'r-1',
                  sessionId: 's-1',
                  studentId: 'st-1',
                  studentName: 'Rahul Kumar',
                  usn: '1XX26CS001',
                  subjectCode: 'CS301',
                  subjectName: 'DSA',
                  departmentCode: 'CSE',
                  semesterNumber: 3,
                  sectionName: 'A',
                  classDate: '2026-12-22',
                  startTime: '09:00:00',
                  endTime: '10:00:00',
                  lecturerName: 'Prof. Ananya',
                  facultyId: 'FAC101',
                  originalStatus: 'ABSENT',
                  currentStatus: 'ABSENT',
                  requestedStatus: 'PRESENT',
                  studentExplanation: 'Attended row 2',
                  requestStatus: 'PENDING',
                  originalSubmittedAt: '2026-12-22T04:30:00Z',
                  correctionDeadlineAt: '2026-12-23T04:30:00Z',
                  serverNow: '2026-12-22T05:30:00Z',
                  locked: false,
                  createdAt: '2026-12-22T05:00:00Z',
                  reviewedAt: null,
                  decisionReason: null,
                  expiredAt: null,
                }],
                totalPages: 1,
                totalElements: 1,
                number: 0,
                size: 15,
              },
            }),
          });
        }
        if (url.includes('/admin/attendance/corrections/overview')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { totalRequests: 1, pendingRequests: 1, approvedRequests: 0, rejectedRequests: 0, expiredRequests: 0, directCorrections: 0 },
            }),
          });
        }
        if (url.includes('/admin/attendance/corrections/audit') || url.includes('/admin/attendance/corrections/requests')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({ success: true, data: { content: [], totalPages: 0, totalElements: 0, number: 0, size: 15 } }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/student/attendance/corrections']}>
            <StudentCorrectionsPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/Attended row 2/i)).toBeInTheDocument();

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/teacher/attendance/corrections']}>
            <TeacherCorrectionsPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    const approveBtn = await screen.findByRole('button', { name: /Approve \(ABSENT → PRESENT\)/i });
    fireEvent.click(approveBtn);
    expect(screen.getByRole('dialog')).toBeInTheDocument();

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/attendance/corrections']}>
            <AdminCorrectionsPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/Append-Only Correction Audit Log/i)).toBeInTheDocument();
  });
});
