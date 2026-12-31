import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AdminTimetablePage } from '../pages/admin/AdminTimetablePage';
import { AdminTimetableEditorPage } from '../pages/admin/AdminTimetableEditorPage';
import { AdminTimetableUploadPage } from '../pages/admin/AdminTimetableUploadPage';

describe('Timetable Lifecycle Management UI', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('requires confirmation before deleting an unused draft and archiving a published timetable on list page', async () => {
    const deleteCalls: string[] = [];
    const archiveCalls: string[] = [];

    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/me')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { userId: 'u-1', loginIdentifier: 'ADMIN01', roles: ['ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 't' } }) });
        }
        if (url.includes('/notifications/unread-count')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { unreadCount: 0 } }) });
        }
        if (url.includes('/admin/timetables/overview')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                publishedTimetables: 1,
                draftTimetables: 1,
                archivedTimetables: 1,
                configuredClassrooms: 5,
                scheduledClasses: 10,
                recentUploads: [
                  {
                    id: 'batch-fail-1',
                    originalFilename: 'broken_schedule.csv',
                    uploadedBy: 'ADMIN01',
                    uploadedAt: '2026-08-01T10:00:00Z',
                    totalRows: 5,
                    validRows: 0,
                    invalidRows: 5,
                    batchStatus: 'FAILED',
                    validationSummary: 'Invalid headers',
                    timetableVersionId: null,
                  },
                ],
              },
            }),
          });
        }
        if (url.includes('/admin/timetables/draft-1') && method === 'DELETE') {
          deleteCalls.push(url);
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: null }) });
        }
        if (url.includes('/admin/timetables/pub-1/archive') && method === 'POST') {
          archiveCalls.push(url);
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { id: 'pub-1', status: 'ARCHIVED' } }) });
        }
        if (url.includes('/admin/timetables/upload-batches/batch-fail-1') && method === 'DELETE') {
          deleteCalls.push(url);
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: null }) });
        }
        if (url.includes('/admin/timetables?')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [
                  {
                    id: 'draft-1',
                    academicYearId: 'y-1',
                    academicYearLabel: '2026-27',
                    departmentId: 'd-1',
                    departmentCode: 'CSE',
                    semesterId: 'sem-1',
                    semesterNumber: 3,
                    sectionId: 'sec-1',
                    sectionName: 'A',
                    versionNumber: 2,
                    effectiveFrom: '2026-08-01',
                    effectiveTo: '2026-12-20',
                    status: 'DRAFT',
                    createdBy: 'ADMIN01',
                    publishedBy: null,
                    publishedAt: null,
                    entryCount: 0,
                    deletable: true,
                    dependentRecordCount: 0,
                  },
                  {
                    id: 'pub-1',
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
                    entryCount: 6,
                    deletable: false,
                    dependentRecordCount: 4,
                  },
                ],
                totalPages: 1,
                totalElements: 2,
                number: 0,
                size: 12,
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
          <MemoryRouter initialEntries={['/admin/timetable']}>
            <Routes>
              <Route path="/admin/timetable" element={<AdminTimetablePage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText('Archived Versions')).toBeInTheDocument();
    expect(screen.getByText(/broken_schedule\.csv/i)).toBeInTheDocument();

    // Delete draft requires confirmation
    fireEvent.click(screen.getByRole('button', { name: /Delete Draft/i }));
    expect(deleteCalls).toHaveLength(0);
    expect(await screen.findByRole('dialog')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Confirm Delete Draft/i }));
    await waitFor(() => expect(deleteCalls.some((u) => u.includes('/draft-1'))).toBe(true));

    // Archive published requires confirmation
    fireEvent.click(screen.getByRole('button', { name: /^Archive$/i }));
    expect(archiveCalls).toHaveLength(0);
    fireEvent.change(screen.getByLabelText(/Archive reason/i), { target: { value: 'Mid-term revision' } });
    fireEvent.click(screen.getByRole('button', { name: /Confirm Archive/i }));
    await waitFor(() => expect(archiveCalls).toHaveLength(1));

    // Discard unsuccessful spreadsheet batch requires confirmation
    fireEvent.click(screen.getByRole('button', { name: /Discard Import/i }));
    fireEvent.click(screen.getByRole('button', { name: /Confirm Discard/i }));
    await waitFor(() => expect(deleteCalls.some((u) => u.includes('/batch-fail-1'))).toBe(true));
  });

  it('supports editing draft dates, confirming entry removal, and viewing version history in editor', async () => {
    const patchCalls: string[] = [];
    const deleteCalls: string[] = [];

    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/me')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { userId: 'u-1', loginIdentifier: 'ADMIN01', roles: ['ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 't' } }) });
        }
        if (url.includes('/notifications/unread-count')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { unreadCount: 0 } }) });
        }
        if (url.includes('/admin/timetables/tt-v2/versions')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: [
                {
                  id: 'tt-v2',
                  academicYearId: 'y-1',
                  academicYearLabel: '2026-27',
                  departmentId: 'd-1',
                  departmentCode: 'CSE',
                  semesterId: 'sem-1',
                  semesterNumber: 3,
                  sectionId: 'sec-1',
                  sectionName: 'A',
                  versionNumber: 2,
                  effectiveFrom: '2026-08-01',
                  effectiveTo: '2026-12-20',
                  status: 'DRAFT',
                  createdBy: 'ADMIN01',
                  publishedBy: null,
                  publishedAt: null,
                  entryCount: 1,
                  deletable: true,
                },
                {
                  id: 'tt-v1',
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
                  status: 'ARCHIVED',
                  createdBy: 'ADMIN01',
                  publishedBy: 'ADMIN01',
                  publishedAt: '2026-08-01T10:00:00Z',
                  archivedBy: 'ADMIN01',
                  archiveReason: 'Superseded by v2',
                  entryCount: 1,
                  deletable: false,
                },
              ],
            }),
          });
        }
        if (url.includes('/admin/timetables/tt-v2/entries/e-1') && method === 'DELETE') {
          deleteCalls.push(url);
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: null }) });
        }
        if (url.endsWith('/admin/timetables/tt-v2') && method === 'PATCH') {
          patchCalls.push(String(init?.body ?? ''));
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { id: 'tt-v2' } }) });
        }
        if (url.endsWith('/admin/timetables/tt-v2')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                summary: {
                  id: 'tt-v2',
                  academicYearId: 'y-1',
                  academicYearLabel: '2026-27',
                  departmentId: 'd-1',
                  departmentCode: 'CSE',
                  semesterId: 'sem-1',
                  semesterNumber: 3,
                  sectionId: 'sec-1',
                  sectionName: 'A',
                  versionNumber: 2,
                  effectiveFrom: '2026-08-01',
                  effectiveTo: '2026-12-20',
                  status: 'DRAFT',
                  createdBy: 'ADMIN01',
                  publishedBy: null,
                  publishedAt: null,
                  entryCount: 1,
                  deletable: true,
                },
                entries: [
                  {
                    id: 'e-1',
                    dayOfWeek: 'MONDAY',
                    periodId: 'p-1',
                    periodNumber: 1,
                    periodLabel: 'P1',
                    startTime: '09:00:00',
                    endTime: '09:55:00',
                    subjectId: 'sub-1',
                    subjectCode: 'BCS301',
                    subjectName: 'Math',
                    facultyAssignmentId: 'fa-1',
                    facultyId: 'FA101',
                    teacherName: 'Dr. Rao',
                    classroomId: 'r-1',
                    roomCode: '101',
                    roomName: 'Room 101',
                    classType: 'LECTURE',
                    notes: null,
                  },
                ],
                periods: [
                  { id: 'p-1', periodNumber: 1, label: 'P1', startTime: '09:00:00', endTime: '09:55:00', periodType: 'TEACHING', displayOrder: 1, active: true },
                ],
              },
            }),
          });
        }
        if (url.includes('/admin/classrooms')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [{ id: 'r-1', roomCode: '101', roomName: 'Room 101', building: 'Main', roomType: 'CLASSROOM', capacity: 60, active: true }] } }) });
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
                    facultyId: 'FA101',
                    teacherName: 'Dr. Rao',
                    subjectId: 'sub-1',
                    subjectCode: 'BCS301',
                    subjectName: 'Math',
                    departmentCode: 'CSE',
                    academicYearLabel: '2026-27',
                    semesterNumber: 3,
                    sectionId: 'sec-1',
                    active: true,
                  },
                ],
              },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: [] }) });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/timetable/tt-v2']}>
            <Routes>
              <Route path="/admin/timetable/:id" element={<AdminTimetableEditorPage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/Version History \(2\)/i)).toBeInTheDocument();
    expect(screen.getByText(/Superseded by v2/i)).toBeInTheDocument();

    // Update draft effective dates
    fireEvent.click(screen.getByRole('button', { name: /Save Dates/i }));
    await waitFor(() => expect(patchCalls).toHaveLength(1));

    // Remove entry requires confirmation
    fireEvent.click(screen.getByRole('button', { name: /^Remove$/i }));
    expect(deleteCalls).toHaveLength(0);
    fireEvent.click(screen.getByRole('button', { name: /Confirm Remove/i }));
    await waitFor(() => expect(deleteCalls).toHaveLength(1));
  });

  it('lists unsuccessful OCR import jobs and requires confirmation before discarding', async () => {
    let discarded = false;
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/me')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { userId: 'u-1', loginIdentifier: 'ADMIN01', roles: ['ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 't' } }) });
        }
        if (url.includes('/notifications/unread-count')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { unreadCount: 0 } }) });
        }
        if (url.includes('/admin/timetables/intelligent-import/jobs/job-fail-1') && method === 'DELETE') {
          discarded = true;
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: null }) });
        }
        if (url.includes('/admin/timetables/intelligent-import/jobs?')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: discarded
                  ? []
                  : [
                      {
                        id: 'job-fail-1',
                        originalFilename: 'blurry_scan.png',
                        sourceFormat: 'PNG',
                        fileSizeBytes: 2048,
                        pageCount: 1,
                        selectedPages: null,
                        extractionMethod: 'IMAGE_OCR',
                        jobStatus: 'FAILED',
                        progressPercent: 40,
                        extractedInstitutionName: null,
                        academicYearId: null,
                        departmentId: null,
                        semesterId: null,
                        sectionId: null,
                        effectiveFrom: null,
                        effectiveTo: null,
                        timetableVersionId: null,
                        errorCode: 'OCR_FAILED',
                        errorMessage: 'Unreadable image',
                        createdBy: 'ADMIN01',
                        createdAt: '2026-08-01T10:00:00Z',
                        expiresAt: '2026-08-02T10:00:00Z',
                      },
                    ],
                totalPages: 1,
                totalElements: discarded ? 0 : 1,
                number: 0,
                size: 15,
              },
            }),
          });
        }
        if (url.includes('/departments') || url.includes('/classrooms') || url.includes('/subjects') || url.includes('/faculty-assignments') || url.includes('/teachers')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [] } }) });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: [] }) });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/timetable/upload']}>
            <Routes>
              <Route path="/admin/timetable/upload" element={<AdminTimetableUploadPage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByText(/blurry_scan\.png/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Discard Import/i }));
    expect(discarded).toBe(false);
    fireEvent.click(screen.getByRole('button', { name: /Confirm Discard/i }));
    await waitFor(() => expect(discarded).toBe(true));
  });
});
