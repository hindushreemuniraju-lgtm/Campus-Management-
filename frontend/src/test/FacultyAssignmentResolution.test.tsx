import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { AdminTimetableUploadPage } from '../pages/admin/AdminTimetableUploadPage';

describe('Faculty Assignment Resolution & Subject Timing Fix UI', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('shows matched existing faculty for missing assignments, creates them in bulk, and fixes timing subject names', async () => {
    let createdAssignments = false;
    let fixedSubject = false;

    const buildJobDetail = () => ({
      job: {
        id: 'job-37',
        originalFilename: 'college_tt.jpeg',
        sourceFormat: 'JPEG',
        fileSizeBytes: 362000,
        pageCount: 1,
        selectedPages: null,
        extractionMethod: 'IMAGE_OCR',
        jobStatus: createdAssignments && fixedSubject ? 'READY_TO_PUBLISH' : 'REVIEW_REQUIRED',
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
      entries: [],
      resolutionSummary: {
        resolvedCount: createdAssignments ? 1 : 0,
        uncertainCount: 0,
        missingCount: createdAssignments ? 0 : 1,
        conflictCount: 0,
        breakCount: 0,
        missingSubjects: [],
        missingFaculty: [],
        missingClassrooms: [],
        missingPeriods: [],
        periodTimingMismatches: [],
        subjectTimingIssues: fixedSubject
          ? []
          : [{ subjectId: 'sub-1', subjectCode: '1BCS301', currentName: '09:00-09:55' }],
        missingAssignments: createdAssignments
          ? []
          : [
              {
                facultyToken: 'Mrs. Ayesha Khanam',
                matchedTeacherId: 't-901',
                matchedFacultyId: 'FAC901',
                matchedTeacherName: 'Ayesha Khanam',
                matchType: 'EXACT_NAME',
                subjectId: 'sub-1',
                subjectCode: '1BCS301',
                subjectName: '09:00-09:55',
                occurrenceCount: 5,
                affectedEntryIds: ['e-1'],
                candidates: [
                  {
                    teacherId: 't-901',
                    facultyId: 'FAC901',
                    fullName: 'Ayesha Khanam',
                    departmentCode: 'CSE',
                    matchType: 'EXACT_NAME',
                    alreadyAssignedToSubject: false,
                  },
                ],
                readyToCreate: true,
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
        if (url.includes('/admin/timetables/intelligent-import/jobs/job-37/create-missing-assignments') && method === 'POST') {
          createdAssignments = true;
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: buildJobDetail() }) });
        }
        if (url.includes('/admin/subjects/sub-1') && method === 'PATCH') {
          fixedSubject = true;
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { id: 'sub-1' } }) });
        }
        if (url.includes('/admin/timetables/intelligent-import/jobs/job-37/revalidate') && method === 'POST') {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: buildJobDetail() }) });
        }
        if (url.includes('/admin/timetables/intelligent-import/jobs/job-37')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: buildJobDetail() }) });
        }
        if (url.includes('/admin/timetables/intelligent-import/jobs?')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({ success: true, data: { content: [buildJobDetail().job], totalPages: 1, totalElements: 1, number: 0, size: 15 } }),
          });
        }
        if (url.includes('/admin/teachers')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: { content: [{ id: 't-901', facultyId: 'FAC901', fullName: 'Ayesha Khanam', departmentCode: 'CSE' }] },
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
                content: createdAssignments
                  ? [
                      {
                        id: 'fa-901',
                        facultyId: 'FAC901',
                        teacherName: 'Ayesha Khanam',
                        subjectId: 'sub-1',
                        subjectCode: '1BCS301',
                        subjectName: 'Mathematics',
                        departmentCode: 'CSE',
                        academicYearLabel: '2026-27',
                        semesterNumber: 3,
                        sectionId: 'sec-1',
                        active: true,
                      },
                    ]
                  : [],
              },
            }),
          });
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

    // Open the existing 37-entry job
    fireEvent.click(await screen.findByRole('button', { name: /^Open$/i }));

    expect(await screen.findByText(/Subject Names Containing Period Timings/i)).toBeInTheDocument();
    expect(screen.getByText(/Matched FAC901 \(Ayesha Khanam\)/i)).toBeInTheDocument();

    // Fix subject timing name
    fireEvent.change(screen.getByLabelText(/Verified subject name for 1BCS301/i), { target: { value: 'Mathematics III' } });
    fireEvent.click(screen.getByRole('button', { name: /Save Subject Name/i }));
    await waitFor(() => expect(fixedSubject).toBe(true));

    // Bulk create matched faculty-subject assignment
    fireEvent.click(screen.getByRole('button', { name: /Bulk Create All Matched Assignments/i }));
    await waitFor(() => expect(createdAssignments).toBe(true));
  });
});
