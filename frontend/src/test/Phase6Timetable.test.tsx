import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AdminTimetablePage } from '../pages/admin/AdminTimetablePage';
import { AdminTimetableEditorPage } from '../pages/admin/AdminTimetableEditorPage';
import { TeacherTimetablePage } from '../pages/teacher/TeacherTimetablePage';
import { StudentTimetablePage } from '../pages/student/StudentTimetablePage';
import { ConflictAlert } from '../components/timetable/TimetableGrid';

function mockTimetableFetch(role: 'ADMIN' | 'TEACHER' | 'STUDENT', studentPublished = true) {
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
      if (url.includes('/admin/timetables/overview')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              publishedTimetables: 2,
              draftTimetables: 1,
              configuredClassrooms: 12,
              scheduledClasses: 34,
              recentUploads: [],
            },
          }),
        });
      }
      if (url.includes('/admin/timetables')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              content: [
                {
                  id: 'tt-1',
                  academicYearId: 'y-1',
                  academicYearLabel: '2026-27',
                  departmentId: 'd-1',
                  departmentCode: 'CSE',
                  semesterId: 'sem-1',
                  semesterNumber: 3,
                  sectionId: 'sec-1',
                  sectionName: 'A',
                  versionNumber: 1,
                  effectiveFrom: '2026-08-01',
                  effectiveTo: '2026-12-20',
                  status: 'PUBLISHED',
                  createdBy: 'ADMIN01',
                  publishedBy: 'ADMIN01',
                  publishedAt: '2026-08-01T10:00:00Z',
                  entryCount: 1,
                },
              ],
              totalPages: 1,
              totalElements: 1,
              number: 0,
              size: 12,
            },
          }),
        });
      }
      if (url.includes('/teacher/timetable') || url.includes('/student/timetable')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            success: true,
            data: {
              published: studentPublished,
              departmentCode: 'CSE',
              academicYearLabel: '2026-27',
              semesterNumber: 3,
              sectionName: 'A',
              effectiveFrom: '2026-08-01',
              effectiveTo: '2026-12-20',
              weekStart: '2026-08-03',
              weekEnd: '2026-08-08',
              today: '2026-08-03',
              totalWeeklyHours: 1,
              currentClass: null,
              nextClass: null,
              periods: [
                {
                  id: 'p-1',
                  periodNumber: 1,
                  label: 'Period 1',
                  startTime: '09:00:00',
                  endTime: '10:00:00',
                  periodType: 'TEACHING',
                  displayOrder: 1,
                  active: true,
                },
                {
                  id: 'p-2',
                  periodNumber: 2,
                  label: 'Short Break',
                  startTime: '10:00:00',
                  endTime: '10:15:00',
                  periodType: 'BREAK',
                  displayOrder: 2,
                  active: true,
                },
              ],
              slots: studentPublished
                ? [
                    {
                      timetableEntryId: 'e-1',
                      timetableVersionId: 'tt-1',
                      facultyAssignmentId: 'fa-1',
                      dayOfWeek: 'MONDAY',
                      periodNumber: 1,
                      periodLabel: 'Period 1',
                      periodType: 'TEACHING',
                      startTime: '09:00:00',
                      endTime: '10:00:00',
                      subjectCode: 'CS301',
                      subjectName: 'Data Structures',
                      classType: 'LECTURE',
                      classroomCode: 'C-301',
                      classroomName: 'CS Hall',
                      building: 'Main',
                      lecturerName: 'Dr. Asha Rao',
                      facultyId: 'FAC101',
                      departmentCode: 'CSE',
                      semesterNumber: 3,
                      sectionName: 'A',
                      currentClass: false,
                      upcomingClass: true,
                    },
                  ]
                : [],
            },
          }),
        });
      }
      return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
    }),
  );
}

describe('SmartCampus Phase 6 Timetable UI', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('renders AdminTimetablePage overview metrics and versions', async () => {
    mockTimetableFetch('ADMIN');
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/timetable']}>
            <AdminTimetablePage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText('Published Timetables')).toBeInTheDocument();
    expect(screen.getByText(/CSE · 2026-27 · Sem 3 · Section A/i)).toBeInTheDocument();
  });

  it('renders TeacherTimetablePage weekly and daily toggle', async () => {
    mockTimetableFetch('TEACHER');
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/teacher/timetable']}>
            <TeacherTimetablePage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findAllByText(/CS301/i)).not.toHaveLength(0);
    fireEvent.click(screen.getByRole('button', { name: /Daily View/i }));
    expect(screen.getByText(/MONDAY Schedule/i)).toBeInTheDocument();
  });

  it('renders StudentTimetablePage unpublished empty state', async () => {
    mockTimetableFetch('STUDENT', false);
    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/student/timetable']}>
            <StudentTimetablePage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/Timetable Not Published Yet/i)).toBeInTheDocument();
  });

  it('renders ConflictAlert with structured conflict details', () => {
    render(
      <ConflictAlert
        conflicts={[
          {
            conflictType: 'TEACHER_CONFLICT',
            dayOfWeek: 'MONDAY',
            startTime: '09:00:00',
            endTime: '10:00:00',
            message: 'FAC101 already scheduled',
            conflictingEntryId: null,
          },
        ]}
      />,
    );

    expect(screen.getByRole('alert')).toHaveTextContent(/1 Scheduling Conflict Detected/i);
    expect(screen.getByText(/TEACHER_CONFLICT/i)).toBeInTheDocument();
  });

  it('shows prerequisite guidance and disables Add Class and Publish Timetable when prerequisites are empty', async () => {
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
              data: { userId: 'u-1', loginIdentifier: 'ADMIN02', roles: ['ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/admin/timetables/tt-empty')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                summary: {
                  id: 'tt-empty',
                  academicYearId: 'y-1',
                  academicYearLabel: '2026-27',
                  departmentId: 'd-1',
                  departmentCode: 'CSE',
                  semesterId: 'sem-1',
                  semesterNumber: 3,
                  sectionId: 'sec-1',
                  sectionName: 'A',
                  versionNumber: 1,
                  effectiveFrom: '2026-08-01',
                  effectiveTo: '2026-12-20',
                  status: 'DRAFT',
                  createdBy: 'ADMIN02',
                  publishedBy: null,
                  publishedAt: null,
                  entryCount: 0,
                },
                entries: [],
                periods: [],
              },
            }),
          });
        }
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({ success: true, data: { content: [], totalPages: 0, totalElements: 0, number: 0, size: 100 } }),
        });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/timetable/tt-empty']}>
            <Routes>
              <Route path="/admin/timetable/:id" element={<AdminTimetableEditorPage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/Setup Required Before Adding Classes/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Configure Periods & Breaks/i })).toHaveAttribute('href', '/admin/periods');
    expect(screen.getByRole('link', { name: /Create Faculty Assignments/i })).toHaveAttribute('href', '/admin/assignments');
    expect(screen.getByRole('link', { name: /Configure Classrooms/i })).toHaveAttribute('href', '/admin/classrooms');
    expect(screen.getByLabelText('Period')).toBeInTheDocument();
    expect(screen.getByLabelText('Subject & Lecturer')).toBeInTheDocument();
    expect(screen.getByLabelText('Classroom')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Add Class/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /Publish Timetable/i })).toBeDisabled();
  });

  it('adds a class, refreshes the grid, validates, and publishes a draft', async () => {
    let entries: unknown[] = [];
    let status: 'DRAFT' | 'PUBLISHED' = 'DRAFT';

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
              data: { userId: 'u-1', loginIdentifier: 'ADMIN02', roles: ['ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 'csrf-1' } }) });
        }
        if (url.includes('/admin/timetables/tt-1/entries') && method === 'POST') {
          entries = [
            {
              id: 'e-1',
              dayOfWeek: 'MONDAY',
              periodId: 'p-1',
              periodNumber: 1,
              periodLabel: 'Period 1',
              startTime: '09:00:00',
              endTime: '10:00:00',
              subjectId: 'sub-1',
              subjectCode: 'CS301',
              subjectName: 'Data Structures',
              facultyAssignmentId: 'fa-1',
              facultyId: 'FAC101',
              teacherName: 'Dr. Asha Rao',
              classroomId: 'r-1',
              roomCode: 'C-301',
              roomName: 'CS Hall',
              classType: 'LECTURE',
              notes: null,
            },
          ];
          return Promise.resolve({ ok: true, status: 201, json: async () => ({ success: true, data: entries[0] }) });
        }
        if (url.includes('/admin/timetables/tt-1/validate') && method === 'POST') {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { valid: true, conflicts: [] } }) });
        }
        if (url.includes('/admin/timetables/tt-1/publish') && method === 'POST') {
          status = 'PUBLISHED';
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { versionNumber: 1, status: 'PUBLISHED' } }) });
        }
        if (url.includes('/admin/timetables/tt-1')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                summary: {
                  id: 'tt-1',
                  academicYearId: 'y-1',
                  academicYearLabel: '2026-27',
                  departmentId: 'd-1',
                  departmentCode: 'CSE',
                  semesterId: 'sem-1',
                  semesterNumber: 3,
                  sectionId: 'sec-1',
                  sectionName: 'A',
                  versionNumber: 1,
                  effectiveFrom: '2026-08-01',
                  effectiveTo: '2026-12-20',
                  status,
                  createdBy: 'ADMIN02',
                  publishedBy: status === 'PUBLISHED' ? 'ADMIN02' : null,
                  publishedAt: null,
                  entryCount: entries.length,
                },
                entries,
                periods: [
                  { id: 'p-1', periodNumber: 1, label: 'Period 1', startTime: '09:00:00', endTime: '10:00:00', periodType: 'TEACHING', displayOrder: 1, active: true },
                ],
              },
            }),
          });
        }
        if (url.includes('/admin/classrooms')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { content: [{ id: 'r-1', roomCode: 'C-301', roomName: 'CS Hall', building: 'Main', roomType: 'CLASSROOM', capacity: 60, active: true }], totalPages: 1, totalElements: 1, number: 0, size: 100 },
            }),
          });
        }
        if (url.includes('/admin/faculty-assignments')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [
                  {
                    id: 'fa-1',
                    facultyId: 'FAC101',
                    teacherName: 'Dr. Asha Rao',
                    subjectId: 'sub-1',
                    subjectCode: 'CS301',
                    subjectName: 'Data Structures',
                    departmentCode: 'CSE',
                    academicYearLabel: '2026-27',
                    semesterNumber: 3,
                    sectionId: 'sec-1',
                    active: true,
                  },
                ],
                totalPages: 1,
                totalElements: 1,
                number: 0,
                size: 100,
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
          <MemoryRouter initialEntries={['/admin/timetable/tt-1']}>
            <Routes>
              <Route path="/admin/timetable/:id" element={<AdminTimetableEditorPage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    const addButton = await screen.findByRole('button', { name: /Add Class/i });
    expect(addButton).toBeEnabled();
    fireEvent.click(addButton);

    expect(await screen.findByRole('status')).toHaveTextContent(/Class added to draft\./i);
    expect(screen.getAllByText(/CS301/i).length).toBeGreaterThan(0);

    fireEvent.click(screen.getByRole('button', { name: /Validate/i }));
    expect(await screen.findByRole('status')).toHaveTextContent(/Validation passed/i);

    fireEvent.click(screen.getByRole('button', { name: /Publish Timetable/i }));
    expect(await screen.findByRole('status')).toHaveTextContent(/Published version v1/i);
  });
});
