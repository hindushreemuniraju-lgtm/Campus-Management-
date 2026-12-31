import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AdminBulkImportPage } from '../pages/admin/AdminBulkImportPage';
import { Navigate } from 'react-router-dom';

describe('Faculty Bulk Import UI', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('previews faculty CSV, shows row-level validation, and commits PENDING_ACTIVATION accounts', async () => {
    let confirmed = false;

    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 'csrf-1' } }) });
        }
        if (url.includes('/admin/teachers/import/preview') && method === 'POST') {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                batchId: 'batch-fac-1',
                filename: 'faculty.csv',
                totalRecords: 2,
                validRecords: 1,
                duplicateRecords: 0,
                invalidRecords: 1,
                rows: [
                  {
                    rowNumber: 2,
                    facultyId: 'FAC901',
                    firstName: 'Aarav',
                    lastName: 'Menon',
                    email: 'aarav.menon@smartcampus.edu',
                    mobileNumber: '+919845000901',
                    departmentCode: 'CSE',
                    designation: 'Professor',
                    joiningDate: '2024-08-01',
                    status: 'VALID',
                    valid: true,
                    errorMessage: '',
                  },
                  {
                    rowNumber: 3,
                    facultyId: 'FAC902',
                    firstName: 'Bad',
                    lastName: 'Dept',
                    email: 'bad@smartcampus.edu',
                    mobileNumber: '+919845000902',
                    departmentCode: 'NOPE',
                    designation: 'Lecturer',
                    joiningDate: '',
                    status: 'INVALID',
                    valid: false,
                    errorMessage: 'Unknown department code: NOPE',
                  },
                ],
              },
            }),
          });
        }
        if (url.includes('/admin/teachers/import/batch-fac-1/confirm') && method === 'POST') {
          confirmed = true;
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                batchId: 'batch-fac-1',
                totalRecords: 2,
                successfulRegistrations: 1,
                duplicateRecords: 0,
                invalidRecords: 1,
                failedRecords: 0,
                activations: [{ facultyId: 'FAC901', devActivationToken: 'FAC-TOK-901' }],
              },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <MemoryRouter>
        <AdminBulkImportPage />
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Faculty Accounts' }));
    expect(screen.getByRole('heading', { name: 'Bulk Faculty Registration' })).toBeInTheDocument();

    const input = screen.getByLabelText(/Upload faculty CSV or Excel file/i);
    fireEvent.change(input, {
      target: { files: [new File(['faculty_id\nFAC901'], 'faculty.csv', { type: 'text/csv' })] },
    });

    expect(await screen.findByText(/Unknown department code: NOPE/)).toBeInTheDocument();
    expect(screen.getByText('Download Errors CSV')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Confirm & Register \(1\)/i }));
    await waitFor(() => expect(confirmed).toBe(true));
    expect(await screen.findByText(/FAC-TOK-901/)).toBeInTheDocument();
  });

  it('loads linked timetable faculty context, redirects legacy route, auto-assigns, and returns to timetable job', async () => {
    let autoAssignCalled = false;

    function LocationProbe() {
      const loc = useLocation();
      const state = loc.state as { autoImportMessage?: string } | null;
      return (
        <div>
          <span data-testid="loc-path">{loc.pathname}{loc.search}</span>
          {state?.autoImportMessage && <span>{state.autoImportMessage}</span>}
        </div>
      );
    }

    function LegacyRedirect() {
      const loc = useLocation();
      return <Navigate to={`/admin/import${loc.search}`} replace />;
    }

    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        const method = (init?.method ?? 'GET').toUpperCase();
        if (url.includes('/auth/csrf')) {
          return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: { token: 'csrf-1' } }) });
        }
        if (url.includes('/faculty-context')) {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: {
                jobId: 'job-123',
                originalFilename: 'college.jpeg',
                jobStatus: 'REVIEW_REQUIRED',
                academicYearId: 'y-1',
                academicYearLabel: '2026-27',
                departmentId: 'd-1',
                departmentCode: 'CSE',
                departmentName: 'Computer Science',
                semesterId: 'sem-1',
                semesterNumber: 3,
                sectionId: 'sec-1',
                sectionName: 'A',
                effectiveFrom: '2026-08-01',
                effectiveTo: '2027-05-31',
                sourceDocumentRead: true,
                legendDetected: true,
                totalUniqueFaculty: 2,
                registeredCount: 1,
                missingCount: 1,
                ambiguousCount: 0,
                faculty: [
                  {
                    rawName: 'Mr. Chethan M S',
                    sourceTokens: ['Mr. Chethan M S', 'MSC'],
                    source: 'GRID_AND_LEGEND',
                    subjectCodes: ['1BCS302'],
                    occurrenceCount: 5,
                    status: 'REGISTERED',
                    matchType: 'EXACT_NAME',
                    matchedTeacherId: 't-902',
                    matchedFacultyId: 'FAC902',
                    matchedFullName: 'Chethan M S',
                    accountStatus: 'ACTIVE',
                    candidateOptions: [],
                    missingSubjectAssignments: ['1BCS302'],
                    jointFaculty: true,
                    suggestedFirstName: 'Chethan',
                    suggestedLastName: 'M S',
                    suggestedDepartmentCode: 'CSE',
                  },
                  {
                    rawName: 'Mrs. New Teacher',
                    sourceTokens: ['Mrs. New Teacher'],
                    source: 'LEGEND',
                    subjectCodes: ['1BCS399'],
                    occurrenceCount: 2,
                    status: 'MISSING',
                    matchType: 'NOT_FOUND',
                    matchedTeacherId: null,
                    matchedFacultyId: null,
                    matchedFullName: null,
                    accountStatus: null,
                    candidateOptions: [],
                    missingSubjectAssignments: [],
                    jointFaculty: false,
                    suggestedFirstName: 'New',
                    suggestedLastName: 'Teacher',
                    suggestedDepartmentCode: 'CSE',
                  },
                ],
              },
            }),
          });
        }
        if (url.includes('/admin/teachers/import/preview') && method === 'POST') {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: {
                batchId: 'batch-ctx-1',
                filename: 'missing.xlsx',
                totalRecords: 1,
                validRecords: 1,
                duplicateRecords: 0,
                invalidRecords: 0,
                rows: [
                  {
                    rowNumber: 2, facultyId: 'FAC999', firstName: 'New', lastName: 'Teacher',
                    email: 'new.teacher@smartcampus.edu', mobileNumber: '+919000000999',
                    departmentCode: 'CSE', designation: 'Assistant Professor', joiningDate: '',
                    status: 'VALID', valid: true, errorMessage: '',
                  },
                ],
              },
            }),
          });
        }
        if (url.includes('/admin/teachers/import/batch-ctx-1/confirm') && method === 'POST') {
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: {
                batchId: 'batch-ctx-1', totalRecords: 1, successfulRegistrations: 1,
                duplicateRecords: 0, invalidRecords: 0, failedRecords: 0,
                activations: [{ facultyId: 'FAC999', devActivationToken: 'TOK-999' }],
              },
            }),
          });
        }
        if (url.includes('/auto-assign-faculty') && method === 'POST') {
          autoAssignCalled = true;
          return Promise.resolve({
            ok: true, status: 200,
            json: async () => ({
              success: true,
              data: {
                assignmentsCreated: 2, assignmentsReused: 0, aliasesCreated: 1,
                ambiguousFaculty: [], missingFaculty: [], missingSubjectCodes: [], jobDetail: {},
              },
            }),
          });
        }
        return Promise.resolve({ ok: true, status: 200, json: async () => ({ success: true, data: {} }) });
      }),
    );

    render(
      <MemoryRouter initialEntries={['/admin/bulk-import?mode=faculty&importJobId=job-123']}>
        <Routes>
          <Route path="/admin/bulk-import" element={<LegacyRedirect />} />
          <Route path="/admin/import" element={<AdminBulkImportPage />} />
          <Route path="/admin/timetable/upload" element={<LocationProbe />} />
        </Routes>
      </MemoryRouter>,
    );

    expect(await screen.findByTestId('timetable-faculty-context')).toBeInTheDocument();
    expect(screen.getByText(/college\.jpeg/)).toBeInTheDocument();
    expect(screen.getByText(/FAC902/)).toBeInTheDocument();
    expect(screen.getByText(/Mrs\. New Teacher/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Prefilled Missing Faculty Excel/i })).toHaveAttribute(
      'href',
      expect.stringContaining('/jobs/job-123/missing-faculty-template?format=xlsx'),
    );

    const input = screen.getByLabelText(/Upload faculty CSV or Excel file/i);
    fireEvent.change(input, {
      target: { files: [new File(['x'], 'missing.xlsx', { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })] },
    });

    fireEvent.click(await screen.findByRole('button', { name: /Confirm & Register \(1\)/i }));

    await waitFor(() => expect(autoAssignCalled).toBe(true));
    expect(await screen.findByTestId('loc-path')).toHaveTextContent('/admin/timetable/upload?importJobId=job-123');
    expect(screen.getByText(/Auto-assigned 2 faculty–subject mapping\(s\)/i)).toBeInTheDocument();
  });
});
