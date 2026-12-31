import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AdminTimetableUploadPage } from '../pages/admin/AdminTimetableUploadPage';

describe('Auto Resolve Timetable UI', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('opens consolidated Auto Resolve preview and applies all verified updates transactionally', async () => {
    let previewCalled = false;
    let applyPayload: Record<string, unknown> | null = null;

    const baseJob = (ready: boolean) => ({
      job: {
        id: 'job-auto-37',
        originalFilename: 'WhatsApp_Image_2026-12-24_at_9.57.40_AM.jpeg',
        sourceFormat: 'JPEG',
        fileSizeBytes: 370794,
        pageCount: 1,
        selectedPages: null,
        extractionMethod: 'IMAGE_OCR',
        jobStatus: ready ? 'READY_TO_PUBLISH' : 'REVIEW_REQUIRED',
        progressPercent: 100,
        extractedInstitutionName: 'College',
        academicYearId: 'y-1',
        departmentId: 'd-1',
        semesterId: 'sem-1',
        sectionId: 'sec-1',
        effectiveFrom: '2026-08-01',
        effectiveTo: '2027-05-31',
        timetableVersionId: null,
        errorCode: null,
        errorMessage: null,
        createdBy: 'ADMIN01',
        createdAt: '2026-12-30T17:00:00Z',
        expiresAt: '2026-12-31T17:00:00Z',
      },
      warnings: [],
      ocrEngineAvailable: true,
      entries: [],
      resolutionSummary: {
        resolvedCount: ready ? 35 : 0,
        uncertainCount: 0,
        missingCount: ready ? 0 : 35,
        conflictCount: 0,
        breakCount: 2,
        missingSubjects: [],
        missingFaculty: [],
        missingClassrooms: [],
        missingPeriods: [],
        periodTimingMismatches: [],
        missingAssignments: [],
        subjectTimingIssues: [],
        activitiesWithoutFaculty: [],
      },
    });

    const previewResponse = {
      jobId: 'job-auto-37',
      sourceDocumentRead: true,
      legendDetected: true,
      legendEntryCount: 10,
      headerPeriodCount: 9,
      defaultRoom: '109',
      campusTimezone: 'Asia/Kolkata',
      counsellors: ['Mrs. Rashmi N'],
      subjects: [
        {
          action: 'CREATE',
          existingSubjectId: null,
          subjectCode: '1BCS304',
          subjectName: 'Operating Systems',
          previousName: null,
          subjectType: 'THEORY',
          credits: 4,
          sourceAliases: ['OS'],
          source: 'LEGEND',
          needsConfirmation: false,
          note: 'Extracted from bottom legend as THEORY.',
        },
        {
          action: 'CREATE',
          existingSubjectId: null,
          subjectCode: 'ACT-TUTORIAL',
          subjectName: 'Tutorial',
          previousName: null,
          subjectType: 'ELECTIVE',
          credits: 0,
          sourceAliases: ['TUTORIAL'],
          source: 'ACTIVITY_TEMPLATE',
          needsConfirmation: true,
          note: '0-credit ELECTIVE template.',
        },
      ],
      periods: [
        {
          action: 'UPDATE_TIMING',
          existingPeriodId: 'p-1',
          periodNumber: 1,
          label: 'Period 1',
          periodType: 'TEACHING',
          currentStartTime: '03:30:00',
          currentEndTime: '04:30:00',
          proposedStartTime: '09:00:00',
          proposedEndTime: '09:55:00',
          displayOrder: 1,
          dependentTimetableEntries: 0,
          needsConfirmation: false,
          note: 'Safe to update.',
        },
        {
          action: 'CREATE',
          existingPeriodId: null,
          periodNumber: 101,
          label: 'Tea Break',
          periodType: 'BREAK',
          currentStartTime: null,
          currentEndTime: null,
          proposedStartTime: '10:50:00',
          proposedEndTime: '11:10:00',
          displayOrder: 3,
          dependentTimetableEntries: 0,
          needsConfirmation: false,
          note: 'Break from header.',
        },
      ],
      classrooms: [
        {
          action: 'REUSE',
          existingClassroomId: 'c-1',
          roomCode: '109',
          roomName: 'Room 109',
          building: 'Main Block',
          roomType: 'CLASSROOM',
          capacity: 60,
          note: 'Matches existing classroom.',
        },
      ],
      assignments: [
        {
          action: 'CREATE',
          subjectCode: '1BCS302',
          subjectId: 'sub-302',
          subjectName: 'Object Oriented Programming with Java',
          teacherId: 't-902',
          facultyId: 'FAC902',
          teacherName: 'Chethan M S',
          sourceToken: 'MSC',
          matchType: 'UNIQUE_INITIAL_ORDER',
          saveAlias: true,
          jointFaculty: true,
          occurrenceCount: 1,
          needsConfirmation: true,
          note: 'Unique initial order.',
        },
        {
          action: 'CREATE',
          subjectCode: '1BCS302',
          subjectId: 'sub-302',
          subjectName: 'Object Oriented Programming with Java',
          teacherId: 't-903',
          facultyId: 'FAC903',
          teacherName: 'Prathibha T S',
          sourceToken: 'PTS',
          matchType: 'UNIQUE_INITIALS',
          saveAlias: true,
          jointFaculty: true,
          occurrenceCount: 1,
          needsConfirmation: false,
          note: 'Joint co-faculty.',
        },
      ],
      activities: [
        {
          classType: 'TUTORIAL',
          rawLabel: 'TUTORIAL',
          proposedSubjectCode: 'ACT-TUTORIAL',
          proposedSubjectName: 'Tutorial',
          existingSubjectId: null,
          allowWithoutFaculty: true,
          confirmWithoutFaculty: true,
          hasLegendFaculty: false,
          matchedFacultyLabels: [],
          occurrenceCount: 2,
          affectedEntryIds: ['e-tut-1', 'e-tut-2'],
          note: 'Policy permits omitting faculty.',
        },
      ],
      entryCorrections: [
        {
          entryId: null,
          rowIndex: 0,
          dayOfWeek: 'MONDAY',
          rawPeriodText: 'P1',
          newPeriodLabel: 'P1',
          rawTimeText: '09:00-09:55',
          currentStartTime: '03:30:00',
          currentEndTime: '04:25:00',
          newStartTime: '09:00:00',
          newEndTime: '09:55:00',
          rawSubjectText: '1BCS301',
          resolvedSubjectCode: '1BCS301',
          rawFacultyText: 'Mrs. Ayesha Khanam',
          resolvedFacultyLabels: ['Mrs. Ayesha Khanam'],
          classType: 'LECTURE',
          spanPeriods: 1,
          reason: 'Asia/Kolkata local time fix.',
        },
      ],
      blockers: [],
      totalEntries: 37,
      readyEntryCount: 35,
      remainingBlockerCount: 0,
      canPublishAfterApply: true,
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
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 't' } }) });
        }
        if (url.includes('/notifications/unread-count')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { unreadCount: 0 } }) });
        }
        if (url.includes('/auto-resolve/preview') && method === 'POST') {
          previewCalled = true;
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: previewResponse }) });
        }
        if (url.includes('/auto-resolve/apply') && method === 'POST') {
          applyPayload = JSON.parse(String(init?.body ?? '{}'));
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: {
                subjectsCreated: 2,
                subjectsUpdated: 0,
                periodsCreated: 1,
                periodsUpdated: 1,
                classroomsCreated: 0,
                assignmentsCreated: 2,
                assignmentsReused: 0,
                aliasesCreated: 2,
                aliasesUpdated: 0,
                entriesCorrected: 37,
                activitiesConfirmedWithoutFaculty: 2,
                remainingBlockers: [],
                jobDetail: baseJob(true),
              },
            }),
          });
        }
        if (url.includes('/jobs/job-auto-37')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: baseJob(false) }) });
        }
        if (url.includes('/jobs?')) {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({ success: true, data: { content: [baseJob(false).job], totalPages: 1, totalElements: 1, number: 0, size: 15 } }),
          });
        }
        if (url.includes('/departments') || url.includes('/classrooms') || url.includes('/subjects') || url.includes('/teachers') || url.includes('/faculty-assignments')) {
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
    fireEvent.click(await screen.findByRole('button', { name: /Auto Resolve Timetable/i }));

    await waitFor(() => expect(previewCalled).toBe(true));
    expect(await screen.findByTestId('auto-resolve-preview')).toBeInTheDocument();
    expect(screen.getAllByText(/Asia\/Kolkata/).length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/1BCS304/)).toBeInTheDocument();
    expect(screen.getByText(/Tea Break/)).toBeInTheDocument();
    expect(screen.getByText(/FAC902 \(Chethan M S\)/)).toBeInTheDocument();
    expect(screen.getByText(/FAC903 \(Prathibha T S\)/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Confirm & Apply All/i }));

    await waitFor(() => expect(applyPayload).not.toBeNull());
    const submitted = applyPayload as unknown as Record<string, unknown>;
    expect(submitted.confirmPermittedActivitiesWithoutFaculty).toBe(true);
    expect(submitted.approvedEntryIdsWithConfirmedNoFaculty).toEqual(['e-tut-1', 'e-tut-2']);
    expect(await screen.findByText(/Auto Resolve applied: 2 subject\(s\) created/i)).toBeInTheDocument();
  });

  it('supports Fresh Analysis showing Before -> After stale vs valid admin diffs', async () => {
    let previewUrl = '';
    let applyPayload: Record<string, unknown> | null = null;

    const job = {
      job: {
        id: 'job-stale-1',
        originalFilename: 'college.jpeg',
        sourceFormat: 'JPEG',
        fileSizeBytes: 370794,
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
        effectiveTo: '2027-05-31',
        timetableVersionId: null,
        errorCode: null,
        errorMessage: null,
        createdBy: 'ADMIN01',
        createdAt: '2026-12-30T17:00:00Z',
        expiresAt: '2026-12-31T17:00:00Z',
      },
      warnings: [],
      ocrEngineAvailable: true,
      entries: [],
      resolutionSummary: {
        resolvedCount: 5,
        uncertainCount: 0,
        missingCount: 30,
        conflictCount: 1,
        breakCount: 1,
        missingSubjects: [],
        missingFaculty: [],
        missingClassrooms: [],
        missingPeriods: [],
        periodTimingMismatches: [],
        missingAssignments: [],
        subjectTimingIssues: [],
        activitiesWithoutFaculty: [],
      },
    };

    const previewResponse = {
      jobId: 'job-stale-1',
      sourceDocumentRead: true,
      legendDetected: true,
      legendEntryCount: 10,
      headerPeriodCount: 9,
      defaultRoom: '109',
      campusTimezone: 'Asia/Kolkata',
      counsellors: ['Mrs. Rashmi N', 'Mrs. Mamatha L'],
      subjects: [
        {
          action: 'UPDATE_NAME',
          existingSubjectId: 'sub-304',
          subjectCode: '1BCS304',
          subjectName: 'Operating Systems',
          previousName: 'os',
          subjectType: 'THEORY',
          credits: 4,
          sourceAliases: ['1BCS304'],
          source: 'LEGEND',
          needsConfirmation: true,
          note: 'Upgrade abbreviation.',
        },
      ],
      periods: [],
      classrooms: [],
      assignments: [],
      activities: [],
      entryCorrections: [],
      blockers: [],
      totalEntries: 37,
      readyEntryCount: 34,
      remainingBlockerCount: 0,
      canPublishAfterApply: true,
      freshAnalysisUsed: true,
      structuralCorruptionDetected: true,
      staleAdminEntriesToReplace: 1,
      validAdminEntriesPreserved: 1,
      replacedEntryDiffs: [
        {
          entryId: 'e-stale',
          rowIndex: 1,
          dayOfWeek: 'MONDAY',
          oldPeriod: 'P2',
          oldTime: '03:30–04:25',
          oldSubject: '1BCS305',
          oldStatus: 'CONFLICT',
          wasResolvedByAdmin: true,
          newPeriod: 'P2',
          newTime: '09:55–10:50',
          newSubject: '1BCS305',
          newFaculty: 'Mrs. Mamatha L',
          action: 'REPLACE_STALE',
          reason: 'Conflicting duplicate slot; Shifted time (03:30–04:25 vs 09:55–10:50)',
        },
        {
          entryId: 'e-valid',
          rowIndex: 33,
          dayOfWeek: 'SATURDAY',
          oldPeriod: 'P2',
          oldTime: '09:55–10:50',
          oldSubject: '1BCS303',
          oldStatus: 'EXACT_MATCH',
          wasResolvedByAdmin: true,
          newPeriod: 'P2',
          newTime: '09:55–10:50',
          newSubject: '1BCS303',
          newFaculty: 'Mrs. Sneha SR',
          action: 'PRESERVE_VALID',
          reason: 'Valid non-conflicting administrator override; preserved.',
        },
      ],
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
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 't' } }) });
        }
        if (url.includes('/notifications/unread-count')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { unreadCount: 0 } }) });
        }
        if (url.includes('/auto-resolve/preview') && method === 'POST') {
          previewUrl = url;
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: previewResponse }) });
        }
        if (url.includes('/auto-resolve/apply') && method === 'POST') {
          applyPayload = JSON.parse(String(init?.body ?? '{}'));
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: {
                subjectsCreated: 0, subjectsUpdated: 1, periodsCreated: 0, periodsUpdated: 0,
                classroomsCreated: 0, assignmentsCreated: 0, assignmentsReused: 0,
                aliasesCreated: 0, aliasesUpdated: 0, entriesCorrected: 36,
                activitiesConfirmedWithoutFaculty: 0, remainingBlockers: [], jobDetail: job,
              },
            }),
          });
        }
        if (url.includes('/jobs/job-stale-1')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: job }) });
        }
        if (url.includes('/jobs?')) {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({ success: true, data: { content: [job.job], totalPages: 1, totalElements: 1, number: 0, size: 15 } }),
          });
        }
        if (url.includes('/departments') || url.includes('/classrooms') || url.includes('/subjects') || url.includes('/teachers') || url.includes('/faculty-assignments')) {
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
    fireEvent.click(await screen.findByRole('button', { name: /Fresh Analysis/i }));

    await waitFor(() => expect(previewUrl).toContain('freshAnalysis=true'));
    expect(await screen.findByText(/Before → After Mapping Diff/i)).toBeInTheDocument();
    expect(screen.getByText(/REPLACE_STALE \(admin\)/)).toBeInTheDocument();
    expect(screen.getByText(/PRESERVE_VALID \(admin\)/)).toBeInTheDocument();
    expect(screen.getByText(/Operating Systems/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Confirm & Apply All/i }));

    await waitFor(() => expect(applyPayload).not.toBeNull());
    expect((applyPayload as unknown as Record<string, unknown>).freshAnalysis).toBe(true);
    expect((applyPayload as unknown as Record<string, unknown>).replaceStaleAdminEntries).toBe(true);
  });

  it('displays stored job effective dates, saves inclusive boundary dates, and clears stale error banners', async () => {
    let contextPatchBody: Record<string, unknown> | null = null;

    const jobState = (effFrom: string) => ({
      job: {
        id: 'job-dates-1',
        originalFilename: 'dates.jpeg',
        sourceFormat: 'JPEG',
        fileSizeBytes: 1000,
        pageCount: 1,
        selectedPages: null,
        extractionMethod: 'IMAGE_OCR',
        jobStatus: effFrom === '2026-07-31' ? 'REVIEW_REQUIRED' : 'READY_TO_PUBLISH',
        progressPercent: 100,
        extractedInstitutionName: 'College',
        academicYearId: 'y-1',
        departmentId: 'd-1',
        semesterId: 'sem-1',
        sectionId: 'sec-1',
        effectiveFrom: effFrom,
        effectiveTo: '2027-05-31',
        timetableVersionId: null,
        errorCode: null,
        errorMessage: null,
        createdBy: 'ADMIN01',
        createdAt: '2026-12-30T17:00:00Z',
        expiresAt: '2026-12-31T17:00:00Z',
      },
      warnings: [],
      ocrEngineAvailable: true,
      entries: [
        {
          id: 'e-1', rowIndex: 0, pageNumber: 1, rawDayText: 'MON', rawPeriodText: 'P1',
          rawTimeText: '09:00-09:55', rawSubjectText: 'CS301', rawFacultyText: 'FAC1',
          rawRoomText: '109', rawClassTypeText: 'LECTURE', dayOfWeek: 'MONDAY',
          periodId: 'p-1', startTime: '09:00:00', endTime: '09:55:00', subjectId: 's-1',
          facultyAssignmentId: 'fa-1', classroomId: 'c-1', classType: 'LECTURE',
          breakSlot: false, spanPeriods: 1, matchStatus: 'EXACT_MATCH',
          confidenceNote: null, validationErrors: [], resolvedByAdmin: false,
        },
      ],
      resolutionSummary: {
        resolvedCount: 1, uncertainCount: 0, missingCount: 0, conflictCount: 0, breakCount: 0,
        missingSubjects: [], missingFaculty: [], missingClassrooms: [], missingPeriods: [],
      },
    });

    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/me')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { userId: 'u-1', loginIdentifier: 'ADMIN01', roles: ['ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false } }) });
        }
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 't' } }) });
        }
        if (url.includes('/notifications/unread-count')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { unreadCount: 0 } }) });
        }
        if (url.includes('/academic-years')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: [{ id: 'y-1', yearLabel: '2026-27', startDate: '2026-08-01', endDate: '2027-05-31' }] }) });
        }
        if (url.includes('/jobs/job-dates-1/publish') && method === 'POST') {
          return Promise.resolve({ ok: false, status: 400, json: async () => ({ success: false, message: 'Effective dates (2026-07-31 to 2027-05-31) must fall within academic year 2026-27' }) });
        }
        if (url.includes('/jobs/job-dates-1/context') && method === 'PATCH') {
          contextPatchBody = JSON.parse(String(init?.body ?? '{}'));
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: jobState('2026-08-01') }) });
        }
        if (url.includes('/jobs/job-dates-1')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: jobState('2026-07-31') }) });
        }
        if (url.includes('/jobs?')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { content: [jobState('2026-07-31').job], totalPages: 1, totalElements: 1, number: 0, size: 15 } }) });
        }
        if (url.includes('/departments') || url.includes('/classrooms') || url.includes('/subjects') || url.includes('/teachers') || url.includes('/faculty-assignments')) {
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
    expect(await screen.findByTestId('job-effective-dates')).toHaveTextContent('2026-07-31');

    fireEvent.click(screen.getByRole('button', { name: /Confirm & Publish/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/2026-07-31/);

    fireEvent.change(screen.getByLabelText('Job Effective From'), { target: { value: '2026-08-01' } });
    fireEvent.click(screen.getByRole('button', { name: /Save Dates & Revalidate/i }));

    expect(await screen.findByRole('alertdialog', { name: /Confirm stored job effective dates update/i })).toBeInTheDocument();
    expect(contextPatchBody).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: /Confirm & Update Dates/i }));

    await waitFor(() => expect(contextPatchBody).not.toBeNull());
    expect((contextPatchBody as unknown as Record<string, unknown>).effectiveFrom).toBe('2026-08-01');
    expect((contextPatchBody as unknown as Record<string, unknown>).effectiveTo).toBe('2027-05-31');
    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument());
    expect(await screen.findByText(/Updated job effective dates to 2026-08-01 – 2027-05-31/i)).toBeInTheDocument();
  });
});
