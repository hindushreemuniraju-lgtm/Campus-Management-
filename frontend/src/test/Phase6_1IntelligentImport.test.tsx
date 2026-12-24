import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AdminTimetableUploadPage } from '../pages/admin/AdminTimetableUploadPage';

describe('Phase 6.1 Intelligent Timetable Import UI', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('extracts a timetable job, shows match statuses, edits an unrecognized entry, and unlocks publish', async () => {
    let resolved = false;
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
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 'csrf-1' } }) });
        }
        if (url.includes('/admin/academic-years')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: [{ id: 'y-1', yearLabel: '2026-27', startDate: '2026-08-01', endDate: '2027-05-31' }] }) });
        }
        if (url.includes('/admin/departments')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [{ id: 'd-1', code: 'CSE', name: 'Computer Science' }] } }) });
        }
        if (url.includes('/admin/semesters')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: [{ id: 's-1', semesterNumber: 3 }] }) });
        }
        if (url.includes('/admin/sections')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: [{ id: 'sec-1', departmentCode: 'CSE', semesterNumber: 3, sectionName: 'A' }] }) });
        }
        if (url.includes('/admin/periods')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: [{ id: 'p-1', periodNumber: 1, label: 'P1', startTime: '09:00:00', endTime: '10:00:00', periodType: 'TEACHING', displayOrder: 1, active: true }] }) });
        }
        if (url.includes('/admin/classrooms')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [{ id: 'c-1', roomCode: 'CR-101', roomName: 'Room 101' }] } }) });
        }
        if (url.includes('/admin/subjects')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [{ id: 'sub-1', code: 'CS301', name: 'Java Programming' }] } }) });
        }
        if (url.includes('/admin/faculty-assignments')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [{ id: 'fa-1', subjectId: 'sub-1', subjectCode: 'CS301', subjectName: 'Java Programming', facultyId: 'FAC01', teacherName: 'Prof. Rao' }] } }) });
        }
        if (url.includes('/admin/timetables/intelligent-import/jobs') && method === 'POST') {
          return Promise.resolve({
            ok: true,
            status: 202,
            json: async () => ({
              success: true,
              data: {
                job: {
                  id: 'job-1',
                  originalFilename: 'cse.pdf',
                  sourceFormat: 'PDF',
                  fileSizeBytes: 2048,
                  pageCount: 1,
                  selectedPages: null,
                  extractionMethod: 'PDF_TEXT',
                  jobStatus: 'REVIEW_REQUIRED',
                  progressPercent: 100,
                  extractedInstitutionName: 'SmartCampus',
                  academicYearId: 'y-1',
                  departmentId: 'd-1',
                  semesterId: 's-1',
                  sectionId: 'sec-1',
                  effectiveFrom: '2026-08-01',
                  effectiveTo: '2027-05-31',
                  timetableVersionId: null,
                  errorCode: null,
                  errorMessage: null,
                  createdBy: 'ADMIN01',
                  createdAt: '2026-12-24T04:00:00Z',
                  expiresAt: '2026-12-25T04:00:00Z',
                },
                warnings: [],
                ocrEngineAvailable: false,
                entries: [
                  {
                    id: 'e-1',
                    rowIndex: 0,
                    pageNumber: 1,
                    rawDayText: 'MONDAY',
                    rawPeriodText: 'P1',
                    rawTimeText: '09:00-10:00',
                    rawSubjectText: 'UNKNOWN',
                    rawFacultyText: 'FAC01',
                    rawRoomText: 'CR-101',
                    rawClassTypeText: 'LECTURE',
                    dayOfWeek: 'MONDAY',
                    periodId: 'p-1',
                    startTime: '09:00:00',
                    endTime: '10:00:00',
                    subjectId: null,
                    facultyAssignmentId: 'fa-1',
                    classroomId: 'c-1',
                    classType: 'LECTURE',
                    breakSlot: false,
                    spanPeriods: 1,
                    matchStatus: 'UNRECOGNIZED',
                    confidenceNote: 'Subject unrecognized',
                    validationErrors: [],
                    resolvedByAdmin: false,
                  },
                ],
              },
            }),
          });
        }
        if (url.includes('/entries/e-1') && method === 'PATCH') {
          resolved = true;
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                job: {
                  id: 'job-1',
                  originalFilename: 'cse.pdf',
                  sourceFormat: 'PDF',
                  fileSizeBytes: 2048,
                  pageCount: 1,
                  selectedPages: null,
                  extractionMethod: 'PDF_TEXT',
                  jobStatus: 'READY_TO_PUBLISH',
                  progressPercent: 100,
                  extractedInstitutionName: 'SmartCampus',
                  academicYearId: 'y-1',
                  departmentId: 'd-1',
                  semesterId: 's-1',
                  sectionId: 'sec-1',
                  effectiveFrom: '2026-08-01',
                  effectiveTo: '2027-05-31',
                  timetableVersionId: null,
                  errorCode: null,
                  errorMessage: null,
                  createdBy: 'ADMIN01',
                  createdAt: '2026-12-24T04:00:00Z',
                  expiresAt: '2026-12-25T04:00:00Z',
                },
                warnings: [],
                ocrEngineAvailable: false,
                entries: [
                  {
                    id: 'e-1',
                    rowIndex: 0,
                    pageNumber: 1,
                    rawDayText: 'MONDAY',
                    rawPeriodText: 'P1',
                    rawTimeText: '09:00-10:00',
                    rawSubjectText: 'UNKNOWN',
                    rawFacultyText: 'FAC01',
                    rawRoomText: 'CR-101',
                    rawClassTypeText: 'LECTURE',
                    dayOfWeek: 'MONDAY',
                    periodId: 'p-1',
                    startTime: '09:00:00',
                    endTime: '10:00:00',
                    subjectId: 'sub-1',
                    facultyAssignmentId: 'fa-1',
                    classroomId: 'c-1',
                    classType: 'LECTURE',
                    breakSlot: false,
                    spanPeriods: 1,
                    matchStatus: 'EXACT_MATCH',
                    confidenceNote: 'Verified by administrator',
                    validationErrors: [],
                    resolvedByAdmin: true,
                  },
                ],
              },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <MemoryRouter>
        <ThemeProvider>
          <AuthProvider>
            <AdminTimetableUploadPage />
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText(/Intelligent PDF \/ Image \/ OCR Import/i)).toBeInTheDocument();
    const input = screen.getByLabelText('Timetable Document File');
    const pdfFile = new File(['%PDF-1.4'], 'cse.pdf', { type: 'application/pdf' });
    fireEvent.change(input, { target: { files: [pdfFile] } });
    fireEvent.click(screen.getByRole('button', { name: /Extract Timetable/i }));

    expect(await screen.findByText('UNRECOGNIZED')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Confirm & Publish/i })).toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    fireEvent.click(screen.getByRole('button', { name: 'Apply Changes' }));

    await waitFor(() => expect(resolved).toBe(true));
    expect(await screen.findByText('EXACT_MATCH')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Confirm & Publish/i })).toBeEnabled();
  });
});
