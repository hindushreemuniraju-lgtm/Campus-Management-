import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { ThemeProvider } from '../context/ThemeContext';
import { AuthProvider } from '../context/AuthContext';
import { TeacherMarksPage } from '../pages/teacher/TeacherMarksPage';
import { TeacherGradebookPage } from '../pages/teacher/TeacherGradebookPage';
import { StudentMarksPage } from '../pages/student/StudentMarksPage';
import { AdminMarksPage } from '../pages/admin/AdminMarksPage';

describe('SmartCampus Phase 9 Internal Marks UI', () => {
  it('renders TeacherMarksPage, TeacherGradebookPage, StudentMarksPage, and AdminMarksPage', async () => {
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
              data: { userId: 'u-1', loginIdentifier: 'FAC01', roles: ['TEACHER', 'STUDENT', 'ADMIN'], accountStatus: 'ACTIVE', mustChangePassword: false },
            }),
          });
        }
        if (url.includes('/teacher/assessments/assess-1')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                assessment: {
                  id: 'assess-1',
                  facultyAssignmentId: 'fa-1',
                  subjectCode: 'CS301',
                  subjectName: 'Java Programming',
                  subjectType: 'THEORY',
                  academicYearLabel: '2026-27',
                  departmentCode: 'CSE',
                  semesterNumber: 3,
                  sectionName: 'A',
                  lecturerName: 'Prof. Rao',
                  facultyId: 'FAC01',
                  policyId: null,
                  policyName: null,
                  componentCode: null,
                  componentName: null,
                  assessmentTitle: 'Internal Assessment 1',
                  assessmentDate: '2026-12-23',
                  maxMarks: 30,
                  description: null,
                  assessmentStatus: 'DRAFT',
                  version: 0,
                  totalStudents: 1,
                  scoredCount: 1,
                  absentCount: 0,
                  unmarkedCount: 0,
                  averageScoredMarks: 26,
                  highestScoredMarks: 26,
                  lowestScoredMarks: 26,
                  publishedAt: null,
                  publishedBy: null,
                },
                roster: [
                  {
                    markId: 'm-1',
                    studentId: 'st-1',
                    usn: '1XX26CS001',
                    studentName: 'Rahul Kumar',
                    resultStatus: 'SCORED',
                    rawMarks: 26,
                    percentage: 86.67,
                    originalPublishedStatus: null,
                    originalPublishedMarks: null,
                    remarks: null,
                    version: 0,
                  },
                ],
              },
            }),
          });
        }
        if (url.includes('/teacher/assessments')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                content: [
                  {
                    id: 'assess-1',
                    subjectCode: 'CS301',
                    subjectName: 'Java Programming',
                    departmentCode: 'CSE',
                    semesterNumber: 3,
                    sectionName: 'A',
                    assessmentTitle: 'Internal Assessment 1',
                    assessmentDate: '2026-12-23',
                    maxMarks: 30,
                    assessmentStatus: 'DRAFT',
                    totalStudents: 1,
                    scoredCount: 1,
                    absentCount: 0,
                    unmarkedCount: 0,
                    averageScoredMarks: 26,
                    policyId: null,
                  },
                ],
                totalPages: 1,
                totalElements: 1,
              },
            }),
          });
        }
        if (url.includes('/student/marks/summary')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                hasPublishedMarks: true,
                publishedAssessmentsCount: 1,
                scoredAssessmentsCount: 1,
                absentAssessmentsCount: 0,
                overallAveragePercentage: 86.67,
                subjects: [
                  {
                    subjectId: 'sub-1',
                    subjectCode: 'CS301',
                    subjectName: 'Java Programming',
                    subjectType: 'THEORY',
                    policyConfigured: false,
                    policyName: null,
                    schemeCode: null,
                    calculationStrategy: null,
                    calculationComplete: false,
                    provisional: true,
                    calculatedInternalMarks: null,
                    maxInternalMarks: null,
                    calculationExplanation: 'Assessment Policy Not Configured',
                    assessments: [
                      {
                        markId: 'm-1',
                        assessmentId: 'assess-1',
                        subjectCode: 'CS301',
                        subjectName: 'Java Programming',
                        componentCode: null,
                        componentName: null,
                        assessmentTitle: 'Internal Assessment 1',
                        assessmentDate: '2026-12-23',
                        maxMarks: 30,
                        resultStatus: 'SCORED',
                        rawMarks: 26,
                        percentage: 86.67,
                        remarks: null,
                        publishedAt: '2026-12-23T10:00:00Z',
                        amended: false,
                        originalPublishedMarks: 26,
                        originalPublishedStatus: 'SCORED',
                      },
                    ],
                  },
                ],
                recentMarks: [],
              },
            }),
          });
        }
        if (url.includes('/admin/marks/overview')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: {
                draftAssessments: 1,
                publishedAssessments: 1,
                activePolicies: 1,
                totalPublishedStudentMarks: 1,
                totalAmendments: 0,
                byDepartment: [],
              },
            }),
          });
        }
        if (url.includes('/admin/marks/reports')) {
          return Promise.resolve({
            ok: true,
            status: 200,
            json: async () => ({
              success: true,
              data: [
                {
                  studentId: 'st-1',
                  usn: '1XX26CS001',
                  studentName: 'Rahul Kumar',
                  totalAssessments: 1,
                  scoredAssessments: 1,
                  absentAssessments: 0,
                  averagePercentage: 86.67,
                },
              ],
            }),
          });
        }
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({ success: true, data: { content: [], totalPages: 0, totalElements: 0 } }),
        });
      }),
    );

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/teacher/marks']}>
            <TeacherMarksPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/Internal Assessment 1/i)).toBeInTheDocument();

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/teacher/marks/assessment/assess-1']}>
            <Routes>
              <Route path="/teacher/marks/assessment/:id" element={<TeacherGradebookPage />} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/1XX26CS001 — Rahul Kumar/i)).toBeInTheDocument();

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/student/marks']}>
            <StudentMarksPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/Assessment Policy Not Configured — showing published raw marks only/i)).toBeInTheDocument();

    render(
      <ThemeProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={['/admin/marks']}>
            <AdminMarksPage />
          </MemoryRouter>
        </AuthProvider>
      </ThemeProvider>,
    );
    expect(await screen.findByText(/Published Assessments/i)).toBeInTheDocument();
  });
});
