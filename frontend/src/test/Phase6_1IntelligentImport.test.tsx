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

  it('supports inline multi-subject faculty registration, PENDING_ACTIVATION token display, and automatic revalidation', async () => {
    let teacherCreated = false;
    let assignmentsCreated = 0;
    let aliasCreated = false;
    let revalidated = false;

    const baseJob = {
      id: 'job-66',
      originalFilename: 'college-tt.jpeg',
      sourceFormat: 'JPEG',
      fileSizeBytes: 362000,
      pageCount: 1,
      selectedPages: null,
      extractionMethod: 'IMAGE_OCR',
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
      createdAt: '2026-12-30T10:00:00Z',
      expiresAt: '2026-12-31T10:00:00Z',
    };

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
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: [{ id: 'p-1', periodNumber: 1, label: 'P1', startTime: '09:00:00', endTime: '09:55:00', periodType: 'TEACHING', displayOrder: 1, active: true }] }) });
        }
        if (url.includes('/admin/classrooms')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [{ id: 'c-1', roomCode: '109', roomName: 'Room 109' }] } }) });
        }
        if (url.includes('/admin/subjects')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [
                  { id: 'sub-1', code: '1BCS301', name: 'Data Structures' },
                  { id: 'sub-2', code: '1BCS305', name: 'Operating Systems' },
                ],
              },
            }),
          });
        }
        if (url.includes('/admin/teachers') && method === 'GET') {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [] } }) });
        }
        if (url.includes('/admin/teachers') && method === 'POST') {
          teacherCreated = true;
          return Promise.resolve({
            ok: true,
            status: 201,
            json: async () => ({
              success: true,
              data: { teacherId: 't-new', userId: 'u-new', facultyId: 'FAC301', devActivationToken: 'ACT-TOKEN-999' },
            }),
          });
        }
        if (url.includes('/admin/timetables/intelligent-import/aliases') && method === 'POST') {
          aliasCreated = true;
          return Promise.resolve({ ok: true, status: 201, json: async () => ({ success: true, data: {} }) });
        }
        if (url.includes('/admin/faculty-assignments') && method === 'POST') {
          assignmentsCreated++;
          return Promise.resolve({ ok: true, status: 201, json: async () => ({ success: true, data: { id: `fa-${assignmentsCreated}` } }) });
        }
        if (url.includes('/admin/faculty-assignments') && method === 'GET') {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [] } }) });
        }
        if (url.includes('/admin/timetables/intelligent-import/jobs/job-66/revalidate') && method === 'POST') {
          revalidated = true;
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                job: { ...baseJob, jobStatus: 'READY_TO_PUBLISH' },
                warnings: [],
                ocrEngineAvailable: true,
                resolutionSummary: {
                  resolvedCount: 2,
                  uncertainCount: 0,
                  missingCount: 0,
                  conflictCount: 0,
                  breakCount: 0,
                  missingSubjects: [],
                  missingFaculty: [],
                  missingClassrooms: [],
                  missingPeriods: [],
                },
                entries: [
                  {
                    id: 'e-1', rowIndex: 0, pageNumber: 1, rawDayText: 'MONDAY', rawPeriodText: 'P1', rawTimeText: '09:00-09:55',
                    rawSubjectText: '1BCS301', rawFacultyText: 'Mrs. Ayesha Khanam', rawRoomText: '109', rawClassTypeText: 'LECTURE',
                    dayOfWeek: 'MONDAY', periodId: 'p-1', startTime: '09:00:00', endTime: '09:55:00',
                    subjectId: 'sub-1', facultyAssignmentId: 'fa-1', classroomId: 'c-1', classType: 'LECTURE',
                    breakSlot: false, spanPeriods: 1, matchStatus: 'EXACT_MATCH', confidenceNote: 'Revalidated', validationErrors: [], resolvedByAdmin: false,
                  },
                  {
                    id: 'e-2', rowIndex: 1, pageNumber: 1, rawDayText: 'TUESDAY', rawPeriodText: 'P1', rawTimeText: '09:00-09:55',
                    rawSubjectText: '1BCS305', rawFacultyText: 'Mrs. Ayesha Khanam', rawRoomText: '109', rawClassTypeText: 'LECTURE',
                    dayOfWeek: 'TUESDAY', periodId: 'p-1', startTime: '09:00:00', endTime: '09:55:00',
                    subjectId: 'sub-2', facultyAssignmentId: 'fa-2', classroomId: 'c-1', classType: 'LECTURE',
                    breakSlot: false, spanPeriods: 1, matchStatus: 'EXACT_MATCH', confidenceNote: 'Revalidated', validationErrors: [], resolvedByAdmin: false,
                  },
                ],
              },
            }),
          });
        }
        if (url.includes('/admin/timetables/intelligent-import/jobs') && method === 'POST') {
          return Promise.resolve({
            ok: true,
            status: 202,
            json: async () => ({
              success: true,
              data: {
                job: baseJob,
                warnings: [],
                ocrEngineAvailable: true,
                resolutionSummary: {
                  resolvedCount: 0,
                  uncertainCount: 0,
                  missingCount: 2,
                  conflictCount: 0,
                  breakCount: 0,
                  missingSubjects: [],
                  missingFaculty: [
                    {
                      category: 'FACULTY',
                      rawValue: 'Mrs. Ayesha Khanam',
                      secondaryHint: '1BCS301',
                      startTimeHint: null,
                      endTimeHint: null,
                      occurrenceCount: 2,
                      affectedEntryIds: ['e-1', 'e-2'],
                    },
                  ],
                  missingClassrooms: [],
                  missingPeriods: [],
                },
                entries: [
                  {
                    id: 'e-1', rowIndex: 0, pageNumber: 1, rawDayText: 'MONDAY', rawPeriodText: 'P1', rawTimeText: '09:00-09:55',
                    rawSubjectText: '1BCS301', rawFacultyText: 'Mrs. Ayesha Khanam', rawRoomText: '109', rawClassTypeText: 'LECTURE',
                    dayOfWeek: 'MONDAY', periodId: 'p-1', startTime: '09:00:00', endTime: '09:55:00',
                    subjectId: 'sub-1', facultyAssignmentId: null, classroomId: 'c-1', classType: 'LECTURE',
                    breakSlot: false, spanPeriods: 1, matchStatus: 'UNRECOGNIZED', confidenceNote: 'Faculty missing', validationErrors: [], resolvedByAdmin: false,
                  },
                  {
                    id: 'e-2', rowIndex: 1, pageNumber: 1, rawDayText: 'TUESDAY', rawPeriodText: 'P1', rawTimeText: '09:00-09:55',
                    rawSubjectText: '1BCS305', rawFacultyText: 'Mrs. Ayesha Khanam', rawRoomText: '109', rawClassTypeText: 'LECTURE',
                    dayOfWeek: 'TUESDAY', periodId: 'p-1', startTime: '09:00:00', endTime: '09:55:00',
                    subjectId: 'sub-2', facultyAssignmentId: null, classroomId: 'c-1', classType: 'LECTURE',
                    breakSlot: false, spanPeriods: 1, matchStatus: 'UNRECOGNIZED', confidenceNote: 'Faculty missing', validationErrors: [], resolvedByAdmin: false,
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
    fireEvent.change(input, { target: { files: [new File(['img'], 'college-tt.jpeg', { type: 'image/jpeg' })] } });
    fireEvent.click(screen.getByRole('button', { name: /Extract Timetable/i }));

    const regBtn = await screen.findByRole('button', { name: 'Register Faculty' });
    fireEvent.click(regBtn);

    expect(screen.getByDisplayValue('Ayesha')).toBeInTheDocument();
    expect(screen.getByDisplayValue('Khanam')).toBeInTheDocument();
    expect(screen.getByText(/PENDING_ACTIVATION/)).toBeInTheDocument();

    fireEvent.change(screen.getByPlaceholderText(/Faculty ID/i), { target: { value: 'FAC301' } });
    fireEvent.change(screen.getByPlaceholderText(/Institutional Email/i), { target: { value: 'ayesha@campus.edu' } });
    fireEvent.change(screen.getByPlaceholderText(/Mobile/i), { target: { value: '+919876543210' } });

    const confirmCheckbox = screen.getByLabelText(/I confirm these academic details are accurate/i);
    fireEvent.click(confirmCheckbox);
    fireEvent.click(screen.getByRole('button', { name: /Confirm & Register \+ Revalidate/i }));

    await waitFor(() => expect(teacherCreated).toBe(true));
    expect(aliasCreated).toBe(true);
    expect(assignmentsCreated).toBe(2);
    expect(revalidated).toBe(true);
    expect(await screen.findByText(/ACT-TOKEN-999/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Confirm & Publish/i })).toBeEnabled();
  });

  it('populates faculty subject selector with BOTH existing DB subjects and extracted unregistered candidates', async () => {
    const createdSubjects: string[] = [];
    let assignmentsCreated = 0;

    const baseJob = {
      id: 'job-subj-fix',
      originalFilename: 'college-37.jpeg',
      sourceFormat: 'JPEG',
      fileSizeBytes: 362000,
      pageCount: 1,
      selectedPages: null,
      extractionMethod: 'IMAGE_OCR',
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
      createdAt: '2026-12-30T10:00:00Z',
      expiresAt: '2026-12-31T10:00:00Z',
    };

    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/me')) {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({ success: true, data: { userId: 'u-1', loginIdentifier: 'ADMIN01', roles: ['ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false } }),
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
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: [{ id: 'p-1', periodNumber: 1, label: 'P1', startTime: '09:00:00', endTime: '09:55:00', periodType: 'TEACHING', displayOrder: 1, active: true }] }) });
        }
        if (url.includes('/admin/classrooms')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [{ id: 'c-1', roomCode: '109', roomName: 'Room 109' }] } }) });
        }
        if (url.includes('/admin/subjects') && method === 'GET') {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [
                  { id: 'db-1', code: 'CS301', name: 'Existing DB Subject 1' },
                  { id: 'db-2', code: 'CS302', name: 'Existing DB Subject 2' },
                ],
              },
            }),
          });
        }
        if (url.includes('/admin/subjects') && method === 'POST') {
          const body = JSON.parse(String(init?.body ?? '{}'));
          createdSubjects.push(body.code);
          return Promise.resolve({
            ok: true, status: 201,
            json: async () => ({ success: true, data: { id: `sub-new-${createdSubjects.length}`, code: body.code, name: body.name } }),
          });
        }
        if (url.includes('/admin/teachers') && method === 'GET') {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [] } }) });
        }
        if (url.includes('/admin/teachers') && method === 'POST') {
          return Promise.resolve({
            ok: true, status: 201,
            json: async () => ({ success: true, data: { teacherId: 't-ayesha', userId: 'u-ayesha', facultyId: 'FACAYESHA', devActivationToken: 'TOK-AYESHA' } }),
          });
        }
        if (url.includes('/admin/faculty-assignments') && method === 'POST') {
          assignmentsCreated++;
          return Promise.resolve({ ok: true, status: 201, json: async () => ({ success: true, data: { id: `fa-${assignmentsCreated}` } }) });
        }
        if (url.includes('/admin/faculty-assignments') && method === 'GET') {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [] } }) });
        }
        if (url.includes('/revalidate') && method === 'POST') {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: {
                job: { ...baseJob, jobStatus: 'READY_TO_PUBLISH' },
                warnings: [],
                ocrEngineAvailable: true,
                resolutionSummary: {
                  resolvedCount: 3, uncertainCount: 0, missingCount: 0, conflictCount: 0, breakCount: 0,
                  missingSubjects: [], missingFaculty: [], missingClassrooms: [], missingPeriods: [],
                },
                entries: [],
              },
            }),
          });
        }
        if (url.includes('/admin/timetables/intelligent-import/jobs') && method === 'POST') {
          return Promise.resolve({
            ok: true, status: 202,
            json: async () => ({
              success: true,
              data: {
                job: baseJob,
                warnings: [],
                ocrEngineAvailable: true,
                resolutionSummary: {
                  resolvedCount: 0, uncertainCount: 0, missingCount: 4, conflictCount: 0, breakCount: 0,
                  missingSubjects: [
                    { category: 'SUBJECT', rawValue: '1BCS301', secondaryHint: 'Data Structures', startTimeHint: null, endTimeHint: null, occurrenceCount: 2, affectedEntryIds: ['e-1'] },
                    { category: 'SUBJECT', rawValue: '1BCS305', secondaryHint: 'Operating Systems', startTimeHint: null, endTimeHint: null, occurrenceCount: 1, affectedEntryIds: ['e-2'] },
                    { category: 'SUBJECT', rawValue: 'Counseling', secondaryHint: null, startTimeHint: null, endTimeHint: null, occurrenceCount: 1, affectedEntryIds: ['e-3'] },
                  ],
                  missingFaculty: [
                    { category: 'FACULTY', rawValue: 'Mrs. Ayesha Khanam', secondaryHint: '1BCS301', startTimeHint: null, endTimeHint: null, occurrenceCount: 2, affectedEntryIds: ['e-1', 'e-2'] },
                  ],
                  missingClassrooms: [],
                  missingPeriods: [],
                },
                entries: [
                  {
                    id: 'e-1', rowIndex: 0, pageNumber: 1, rawDayText: 'MONDAY', rawPeriodText: 'P1', rawTimeText: '09:00-09:55',
                    rawSubjectText: '1BCS301', rawFacultyText: 'Mrs. Ayesha Khanam', rawRoomText: '109', rawClassTypeText: 'LECTURE',
                    dayOfWeek: 'MONDAY', periodId: 'p-1', startTime: '09:00:00', endTime: '09:55:00',
                    subjectId: null, facultyAssignmentId: null, classroomId: 'c-1', classType: 'LECTURE',
                    breakSlot: false, spanPeriods: 1, matchStatus: 'UNRECOGNIZED', confidenceNote: 'Unregistered', validationErrors: [], resolvedByAdmin: false,
                  },
                  {
                    id: 'e-2', rowIndex: 1, pageNumber: 1, rawDayText: 'TUESDAY', rawPeriodText: 'P1', rawTimeText: '09:00-09:55',
                    rawSubjectText: '1BCS305', rawFacultyText: 'Mrs. Ayesha Khanam', rawRoomText: '109', rawClassTypeText: 'LECTURE',
                    dayOfWeek: 'TUESDAY', periodId: 'p-1', startTime: '09:00:00', endTime: '09:55:00',
                    subjectId: null, facultyAssignmentId: null, classroomId: 'c-1', classType: 'LECTURE',
                    breakSlot: false, spanPeriods: 1, matchStatus: 'UNRECOGNIZED', confidenceNote: 'Unregistered', validationErrors: [], resolvedByAdmin: false,
                  },
                  {
                    id: 'e-3', rowIndex: 2, pageNumber: 1, rawDayText: 'MONDAY', rawPeriodText: 'P8', rawTimeText: '15:50-16:45',
                    rawSubjectText: 'Counseling', rawFacultyText: null, rawRoomText: '109', rawClassTypeText: 'LECTURE',
                    dayOfWeek: 'MONDAY', periodId: 'p-1', startTime: '15:50:00', endTime: '16:45:00',
                    subjectId: null, facultyAssignmentId: null, classroomId: 'c-1', classType: 'LECTURE',
                    breakSlot: false, spanPeriods: 1, matchStatus: 'UNRECOGNIZED', confidenceNote: 'Activity', validationErrors: [], resolvedByAdmin: false,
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
    fireEvent.change(screen.getByLabelText('Timetable Document File'), {
      target: { files: [new File(['img'], 'college-37.jpeg', { type: 'image/jpeg' })] },
    });
    fireEvent.click(screen.getByRole('button', { name: /Extract Timetable/i }));

    fireEvent.click(await screen.findByRole('button', { name: 'Register Faculty' }));

    // Both existing DB subjects AND extracted unregistered subjects are shown in the selector
    expect(screen.getAllByText(/CS301 — Existing DB Subject 1/).length).toBeGreaterThan(0);
    expect(screen.getAllByText(/CS302 — Existing DB Subject 2/).length).toBeGreaterThan(0);
    expect(screen.getAllByText(/1BCS301 — Data Structures/).length).toBeGreaterThan(0);
    expect(screen.getAllByText(/1BCS305 — Operating Systems/).length).toBeGreaterThan(0);
    expect(screen.getAllByText(/Counseling/).length).toBeGreaterThan(0);

    // Unregistered subject verification panel appears automatically for preselected 1BCS301 & 1BCS305
    expect(screen.getByText(/Unregistered Subject Verification/i)).toBeInTheDocument();

    fireEvent.change(screen.getByPlaceholderText(/Faculty ID/i), { target: { value: 'FACAYESHA' } });
    fireEvent.change(screen.getByPlaceholderText(/Institutional Email/i), { target: { value: 'ayesha@campus.edu' } });
    fireEvent.change(screen.getByPlaceholderText(/Mobile/i), { target: { value: '+919876543210' } });
    fireEvent.click(screen.getByLabelText(/I confirm these academic details are accurate/i));
    fireEvent.click(screen.getByRole('button', { name: /Confirm & Register \+ Revalidate/i }));

    await waitFor(() => expect(createdSubjects).toEqual(['1BCS301', '1BCS305']));
    expect(assignmentsCreated).toBe(2);
    expect(await screen.findByText(/TOK-AYESHA/)).toBeInTheDocument();
  });
});
