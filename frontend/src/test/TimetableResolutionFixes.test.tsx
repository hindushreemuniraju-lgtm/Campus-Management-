import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AdminTimetableUploadPage } from '../pages/admin/AdminTimetableUploadPage';

describe('Timetable Resolution Fixes UI', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('handles activities without faculty, filters placeholders, fixes subject enums & THEORY classification, scopes teacher preselection, and blocks extending P1', async () => {
    let confirmNoFacultyPayload: Record<string, unknown> | null = null;
    let assignActivityPayload: Record<string, unknown> | null = null;

    const buildJob = (confirmedTutorial: boolean) => ({
      job: {
        id: 'job-fixes',
        originalFilename: 'college_37.jpeg',
        sourceFormat: 'JPEG',
        fileSizeBytes: 362000,
        pageCount: 1,
        selectedPages: null,
        extractionMethod: 'IMAGE_OCR',
        jobStatus: 'REVIEW_REQUIRED',
        progressPercent: 100,
        extractedInstitutionName: 'College',
        academicYearId: 'y-1',
        departmentId: 'd-1',
        semesterId: 'sem-1',
        sectionId: 'sec-1',
        effectiveFrom: '2026-08-01',
        effectiveTo: '2026-12-20',
        timetableVersionId: null,
        errorCode: null,
        errorMessage: null,
        createdBy: 'ADMIN01',
        createdAt: '2026-12-30T10:00:00Z',
        expiresAt: '2026-12-31T10:00:00Z',
      },
      warnings: [],
      ocrEngineAvailable: true,
      entries: [
        {
          id: 'e-301', rowIndex: 0, pageNumber: 1, rawDayText: 'MONDAY', rawPeriodText: 'P1', rawTimeText: '09:00-09:55',
          rawSubjectText: '1BCS301', rawFacultyText: 'Mrs. Ayesha Khanam', rawRoomText: '109', rawClassTypeText: 'LECTURE',
          dayOfWeek: 'MONDAY', periodId: 'p-1', startTime: '09:00:00', endTime: '09:55:00',
          subjectId: null, facultyAssignmentId: null, classroomId: 'c-1', classType: 'LECTURE',
          breakSlot: false, spanPeriods: 1, matchStatus: 'UNRECOGNIZED', confidenceNote: null, validationErrors: [], resolvedByAdmin: false,
        },
        {
          id: 'e-304', rowIndex: 1, pageNumber: 1, rawDayText: 'MONDAY', rawPeriodText: 'P4', rawTimeText: '11:10-13:00',
          rawSubjectText: '1BCS304', rawFacultyText: 'Mrs. Rashmi N', rawRoomText: '109', rawClassTypeText: 'LAB',
          dayOfWeek: 'MONDAY', periodId: 'p-1', startTime: '11:10:00', endTime: '13:00:00',
          subjectId: null, facultyAssignmentId: null, classroomId: 'c-1', classType: 'LAB',
          breakSlot: false, spanPeriods: 2, matchStatus: 'UNRECOGNIZED', confidenceNote: null, validationErrors: [], resolvedByAdmin: false,
        },
        {
          id: 'e-305', rowIndex: 2, pageNumber: 1, rawDayText: 'TUESDAY', rawPeriodText: 'P2', rawTimeText: '09:55-13:00',
          rawSubjectText: '1BCS305', rawFacultyText: 'KGJ + KGM', rawRoomText: '109', rawClassTypeText: 'LAB',
          dayOfWeek: 'TUESDAY', periodId: 'p-1', startTime: '09:55:00', endTime: '13:00:00',
          subjectId: null, facultyAssignmentId: null, classroomId: 'c-1', classType: 'LAB',
          breakSlot: false, spanPeriods: 4, matchStatus: 'UNRECOGNIZED', confidenceNote: null, validationErrors: [], resolvedByAdmin: false,
        },
        {
          id: 'e-counsel', rowIndex: 3, pageNumber: 1, rawDayText: 'MONDAY', rawPeriodText: 'P8', rawTimeText: '15:50-16:45',
          rawSubjectText: 'Counseling', rawFacultyText: null, rawRoomText: '109', rawClassTypeText: 'COUNSELING',
          dayOfWeek: 'MONDAY', periodId: 'p-1', startTime: '15:50:00', endTime: '16:45:00',
          subjectId: null, facultyAssignmentId: null, classroomId: 'c-1', classType: 'COUNSELING',
          breakSlot: false, spanPeriods: 1, matchStatus: 'UNRECOGNIZED', confidenceNote: null, validationErrors: [], resolvedByAdmin: false,
        },
      ],
      resolutionSummary: {
        resolvedCount: 0,
        uncertainCount: 0,
        missingCount: 4,
        conflictCount: 0,
        breakCount: 0,
        missingSubjects: [
          { category: 'SUBJECT', rawValue: '1BCS304', secondaryHint: 'Operating Systems', startTimeHint: null, endTimeHint: null, occurrenceCount: 1, affectedEntryIds: ['e-304'] },
          { category: 'SUBJECT', rawValue: '1BCS301', secondaryHint: 'Mathematics', startTimeHint: null, endTimeHint: null, occurrenceCount: 1, affectedEntryIds: ['e-301'] },
        ],
        missingFaculty: [
          // Defensive placeholder filter test: must NOT render in UI
          { category: 'FACULTY', rawValue: '(Missing Faculty)', secondaryHint: 'TUTORIAL', startTimeHint: null, endTimeHint: null, occurrenceCount: 1, affectedEntryIds: ['e-tut'] },
          { category: 'FACULTY', rawValue: 'No faculty listed (Counseling)', secondaryHint: 'Counseling', startTimeHint: null, endTimeHint: null, occurrenceCount: 1, affectedEntryIds: ['e-counsel'] },
          { category: 'FACULTY', rawValue: 'Mrs. Ayesha Khanam', secondaryHint: '1BCS301', startTimeHint: null, endTimeHint: null, occurrenceCount: 1, affectedEntryIds: ['e-301'] },
        ],
        missingClassrooms: [],
        missingPeriods: [],
        periodTimingMismatches: [
          {
            periodId: 'p-1',
            periodNumber: 1,
            periodLabel: 'Period 1',
            configuredStartTime: '09:00:00',
            configuredEndTime: '09:55:00',
            extractedStartTime: '09:00:00',
            extractedEndTime: '10:50:00',
            occurrenceCount: 1,
            affectedEntryIds: ['e-lab'],
          },
        ],
        activitiesWithoutFaculty: [
          ...(confirmedTutorial
            ? []
            : [{
                classType: 'TUTORIAL',
                subjectLabel: 'TUTORIAL',
                subjectId: null,
                allowWithoutFaculty: true,
                requiresAdminConfirmation: true,
                policyDescription: 'Tutorials may omit faculty with confirmation.',
                occurrenceCount: 2,
                affectedEntryIds: ['e-tut-1', 'e-tut-2'],
              }]),
          {
            classType: 'COUNSELING',
            subjectLabel: 'Counseling',
            subjectId: 'sub-counsel',
            allowWithoutFaculty: true,
            requiresAdminConfirmation: true,
            policyDescription: 'Counseling may omit faculty with confirmation.',
            occurrenceCount: 1,
            affectedEntryIds: ['e-counsel'],
          },
          {
            classType: 'DEPARTMENT_ACTIVITY',
            subjectLabel: 'DEPT ACTVITY',
            subjectId: null,
            allowWithoutFaculty: true,
            requiresAdminConfirmation: true,
            policyDescription: 'Department activities may omit faculty with confirmation.',
            occurrenceCount: 1,
            affectedEntryIds: ['e-dept'],
          },
          {
            classType: 'LECTURE',
            subjectLabel: '1BCS304',
            subjectId: 'sub-304',
            allowWithoutFaculty: false,
            requiresAdminConfirmation: true,
            policyDescription: 'Core lectures require faculty.',
            occurrenceCount: 1,
            affectedEntryIds: ['e-304'],
          },
        ],
      },
    });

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
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 't' } }) });
        }
        if (url.includes('/notifications/unread-count')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { unreadCount: 0 } }) });
        }
        if (url.includes('/bulk-resolve-all') && method === 'POST') {
          confirmNoFacultyPayload = JSON.parse(String(init?.body ?? '{}'));
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: buildJob(true) }) });
        }
        if (url.includes('/create-missing-assignments') && method === 'POST') {
          assignActivityPayload = JSON.parse(String(init?.body ?? '{}'));
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: buildJob(true) }) });
        }
        if (url.includes('/jobs/job-fixes')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: buildJob(false) }) });
        }
        if (url.includes('/jobs?')) {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({ success: true, data: { content: [buildJob(false).job], totalPages: 1, totalElements: 1, number: 0, size: 15 } }),
          });
        }
        if (url.includes('/admin/teachers')) {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: { content: [{ id: 't-901', facultyId: 'FAC901', firstName: 'Ayesha', lastName: 'Khanam', email: 'ayesha@example.com', departmentCode: 'CSE', designation: 'Assistant Professor', accountStatus: 'ACTIVE' }] },
            }),
          });
        }
        if (url.includes('/admin/faculty-assignments')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [] } }) });
        }
        if (url.includes('/departments') || url.includes('/classrooms') || url.includes('/subjects')) {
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

    fireEvent.click(await screen.findByRole('button', { name: /^Open$/i }));

    // 1. Placeholder strings never shown in Missing Faculty / Assignments
    expect(await screen.findByText(/Activities & Slots Without Faculty/i)).toBeInTheDocument();
    expect(screen.queryByText(/^\(Missing Faculty\)$/)).not.toBeInTheDocument();
    expect(screen.queryByText(/No faculty listed \(Counseling\)/)).not.toBeInTheDocument();

    // 2. Multi-period mismatch 09:00-10:50 vs Period 1 09:00-09:55 MUST hide "Update DB Period"
    expect(screen.getByText(/Multi-period block: configure subsequent period/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Update DB Period/i })).not.toBeInTheDocument();

    // 3. LECTURE without faculty disables Confirm Without Faculty; TUTORIAL enables it
    const confirmButtons = screen.getAllByRole('button', { name: /Confirm Without Faculty/i });
    expect(confirmButtons).toHaveLength(4);
    expect(confirmButtons[0]).toBeEnabled();
    expect(confirmButtons[1]).toBeEnabled();
    expect(confirmButtons[2]).toBeEnabled();
    expect(confirmButtons[3]).toBeDisabled();

    // Confirm Tutorial without faculty -> sends confirmNoFacultyEntryIds
    fireEvent.click(confirmButtons[0]);
    await waitFor(() =>
      expect(confirmNoFacultyPayload).toEqual({ confirmNoFacultyEntryIds: ['e-tut-1', 'e-tut-2'] }),
    );

    // Assign existing faculty to Counseling -> sends saveAlias: false, facultyToken: ''
    fireEvent.change(screen.getByLabelText(/Assign existing faculty for Counseling/i), { target: { value: 't-901' } });
    const assignBtns = screen.getAllByRole('button', { name: /^Assign Faculty$/i });
    fireEvent.click(assignBtns[0]);
    await waitFor(() =>
      expect(assignActivityPayload).toEqual({
        items: [{ teacherId: 't-901', subjectId: 'sub-counsel', facultyToken: '', saveAlias: false }],
      }),
    );

    // 4. Register 1BCS304 (even though its slot has classType=LAB and span=2) -> defaults to THEORY and backend enum options only!
    const regButtons = screen.getAllByRole('button', { name: /^Register$/i });
    fireEvent.click(regButtons[0]);
    const typeSelect = screen.getByDisplayValue('THEORY') as HTMLSelectElement;
    const optionValues = Array.from(typeSelect.options).map((o) => o.value);
    expect(optionValues).toEqual(['THEORY', 'LABORATORY', 'PROJECT', 'ELECTIVE']);

    // 5. Open Register Faculty for Mrs. Ayesha Khanam -> ONLY 1BCS301 is preselected (NOT 1BCS304, 1BCS305, or Counseling!)
    fireEvent.click(screen.getByRole('button', { name: /^Register Faculty$/i }));
    const checkboxFor = (pattern: RegExp) => screen.getByRole('checkbox', { name: pattern }) as HTMLInputElement;
    expect(checkboxFor(/1BCS301/)).toBeChecked();
    expect(checkboxFor(/1BCS304/)).not.toBeChecked();
    expect(checkboxFor(/1BCS305/)).not.toBeChecked();
    expect(checkboxFor(/Counseling/)).not.toBeChecked();
  });
});
