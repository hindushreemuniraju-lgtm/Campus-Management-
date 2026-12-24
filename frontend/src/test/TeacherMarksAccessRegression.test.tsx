import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { ProtectedRoute } from '../components/common/ProtectedRoute';
import { TeacherMarksPage } from '../pages/teacher/TeacherMarksPage';

describe('TeacherMarks Access Denied & Multi-Tab Sync Regression', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('never displays My Assessments (0) or empty state on 403/503 error and recovers on Retry', async () => {
    let failMode: '403' | '503' | 'ok' = '503';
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
              data: { userId: 'u-t', loginIdentifier: 'FA123458', roles: ['TEACHER'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/teacher/assessments')) {
          if (failMode === '503') {
            return Promise.resolve({
              ok: false,
              status: 503,
              json: async () => ({ code: 'SERVICE_UNAVAILABLE', message: 'Temporarily down' }),
            });
          }
          if (failMode === '403') {
            return Promise.resolve({
              ok: false,
              status: 403,
              json: async () => ({ code: 'FORBIDDEN', message: 'Access denied' }),
            });
          }
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [
                  {
                    id: 'a-1',
                    departmentCode: 'CSE',
                    semesterNumber: 3,
                    sectionName: 'A',
                    subjectCode: 'CS301',
                    subjectName: 'Java Programming',
                    assessmentTitle: 'IA 01',
                    assessmentDate: '2026-12-24',
                    maxMarks: 30,
                    assessmentStatus: 'PUBLISHED',
                    totalStudents: 1,
                    scoredCount: 1,
                    absentCount: 0,
                    unmarkedCount: 0,
                  },
                ],
                totalPages: 1,
                totalElements: 1,
                number: 0,
                size: 10,
              },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { unreadCount: 0 } }) });
      }),
    );

    render(
      <MemoryRouter initialEntries={['/teacher/marks']}>
        <ThemeProvider>
          <AuthProvider>
            <TeacherMarksPage />
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByRole('alert')).toHaveTextContent(/Server error while loading assessments/i);
    expect(screen.queryByText(/My Assessments \(0\)/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/No internal assessments created yet/i)).not.toBeInTheDocument();

    failMode = 'ok';
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    expect(await screen.findByText('My Assessments (1)')).toBeInTheDocument();
    expect(await screen.findByText('IA 01')).toBeInTheDocument();
  });

  it('re-syncs AuthContext and leaves stale TEACHER route when another tab logs in as STUDENT', async () => {
    let activeRole: 'TEACHER' | 'STUDENT' = 'TEACHER';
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
              data:
                activeRole === 'TEACHER'
                  ? { userId: 'u-t', loginIdentifier: 'FA123458', roles: ['TEACHER'], accountStatus: 'ACTIVE', mustChangePassword: false }
                  : { userId: 'u-s', loginIdentifier: '1SV25CS042', roles: ['STUDENT'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/teacher/assessments')) {
          if (activeRole === 'STUDENT') {
            return Promise.resolve({
              ok: false,
              status: 403,
              json: async () => ({ code: 'FORBIDDEN', message: 'Access denied for your current role' }),
            });
          }
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({ success: true, data: { content: [], totalPages: 0, totalElements: 0, number: 0, size: 10 } }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { unreadCount: 0 } }) });
      }),
    );

    render(
      <MemoryRouter initialEntries={['/teacher/marks']}>
        <ThemeProvider>
          <AuthProvider>
            <Routes>
              <Route
                path="/teacher/marks"
                element={
                  <ProtectedRoute allowedRoles={['TEACHER']}>
                    <TeacherMarksPage />
                  </ProtectedRoute>
                }
              />
              <Route path="/unauthorized" element={<div>Unauthorized Role Redirect</div>} />
            </Routes>
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText('My Assessments (0)')).toBeInTheDocument();

    // Simulate Tab 2 logging in as student 1SV25CS042, overwriting shared JSESSIONID
    activeRole = 'STUDENT';
    fireEvent.click(screen.getByRole('button', { name: 'Refresh' }));

    await waitFor(() => {
      expect(screen.getByText('Unauthorized Role Redirect')).toBeInTheDocument();
    });
  });
});
