import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { RouteErrorBoundary } from '../components/common/RouteErrorBoundary';
import { Navbar } from '../components/layout/Navbar';
import { Footer } from '../components/layout/Footer';
import { LandingPage } from '../pages/public/LandingPage';
import { LoginPage } from '../pages/auth/LoginPage';
import { ActivateAccountPage } from '../pages/auth/ActivateAccountPage';
import { ForgotPasswordPage } from '../pages/auth/ForgotPasswordPage';
import { ResetPasswordPage } from '../pages/auth/ResetPasswordPage';
import { ChangePasswordPage } from '../pages/auth/ChangePasswordPage';
import { UnauthorizedPage } from '../pages/auth/UnauthorizedPage';
import { StudentDashboardPage } from '../pages/student/StudentDashboardPage';
import { StudentSubjectsPage } from '../pages/student/StudentSubjectsPage';
import { StudentProfilePage } from '../pages/student/StudentProfilePage';
import { StudentTimetablePage } from '../pages/student/StudentTimetablePage';
import { StudentAttendancePage } from '../pages/student/StudentAttendancePage';
import { StudentCorrectionsPage } from '../pages/student/StudentCorrectionsPage';
import { StudentMarksPage } from '../pages/student/StudentMarksPage';
import { TeacherDashboardPage } from '../pages/teacher/TeacherDashboardPage';
import { TeacherAssignmentsPage } from '../pages/teacher/TeacherAssignmentsPage';
import { TeacherStudentsPage } from '../pages/teacher/TeacherStudentsPage';
import { TeacherProfilePage } from '../pages/teacher/TeacherProfilePage';
import { TeacherTimetablePage } from '../pages/teacher/TeacherTimetablePage';
import { TeacherAdjustmentsPage } from '../pages/teacher/TeacherAdjustmentsPage';
import { TeacherAttendancePage } from '../pages/teacher/TeacherAttendancePage';
import { TeacherAttendanceRegisterPage } from '../pages/teacher/TeacherAttendanceRegisterPage';
import { TeacherCorrectionsPage } from '../pages/teacher/TeacherCorrectionsPage';
import { TeacherMarksPage } from '../pages/teacher/TeacherMarksPage';
import { TeacherMarksCreatePage } from '../pages/teacher/TeacherMarksCreatePage';
import { TeacherGradebookPage } from '../pages/teacher/TeacherGradebookPage';
import { TeacherMarksUploadPage } from '../pages/teacher/TeacherMarksUploadPage';
import { AdminDashboardPage } from '../pages/admin/AdminDashboardPage';
import { AdminAcademicsPage } from '../pages/admin/AdminAcademicsPage';
import { AdminStudentsPage } from '../pages/admin/AdminStudentsPage';
import { AdminTeachersPage } from '../pages/admin/AdminTeachersPage';
import { AdminAssignmentsPage } from '../pages/admin/AdminAssignmentsPage';
import { AdminTimetablePage } from '../pages/admin/AdminTimetablePage';
import { AdminTimetableEditorPage } from '../pages/admin/AdminTimetableEditorPage';
import { AdminTimetableUploadPage } from '../pages/admin/AdminTimetableUploadPage';
import { AdminAdjustmentsPage } from '../pages/admin/AdminAdjustmentsPage';
import { AdminClassroomsPage } from '../pages/admin/AdminClassroomsPage';
import { AdminPeriodsPage } from '../pages/admin/AdminPeriodsPage';
import { AdminAttendancePage } from '../pages/admin/AdminAttendancePage';
import { AdminCorrectionsPage } from '../pages/admin/AdminCorrectionsPage';
import { AdminAssessmentPoliciesPage } from '../pages/admin/AdminAssessmentPoliciesPage';
import { AdminMarksPage } from '../pages/admin/AdminMarksPage';
import { AdminNotificationsPage } from '../pages/admin/AdminNotificationsPage';
import { NotificationsPage } from '../pages/common/NotificationsPage';
import { AdminBulkImportPage } from '../pages/admin/AdminBulkImportPage';
import { AdminAccountsPage } from '../pages/admin/AdminAccountsPage';
import { AdminSetupPage } from '../pages/admin/AdminSetupPage';
import { StudentPreviewPage } from '../pages/student/StudentPreviewPage';
import { TeacherPreviewPage } from '../pages/teacher/TeacherPreviewPage';
import { AdminPreviewPage } from '../pages/admin/AdminPreviewPage';
import { ProtectedRoute } from '../components/common/ProtectedRoute';

function PublicLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="min-h-screen flex flex-col">
      <Navbar />
      <main className="flex-1">{children}</main>
      <Footer />
    </div>
  );
}

function LegacyBulkImportRedirect() {
  const location = useLocation();
  return <Navigate to={`/admin/import${location.search}`} replace />;
}

export function AppRoutes() {
  const location = useLocation();
  return (
    <RouteErrorBoundary resetKey={location.pathname}>
      <Routes>
      <Route path="/" element={<PublicLayout><LandingPage /></PublicLayout>} />
      <Route path="/login" element={<PublicLayout><LoginPage /></PublicLayout>} />
      <Route path="/auth/placeholder" element={<PublicLayout><LoginPage /></PublicLayout>} />
      <Route path="/activate" element={<PublicLayout><ActivateAccountPage /></PublicLayout>} />
      <Route path="/forgot-password" element={<PublicLayout><ForgotPasswordPage /></PublicLayout>} />
      <Route path="/reset-password" element={<PublicLayout><ResetPasswordPage /></PublicLayout>} />
      <Route path="/unauthorized" element={<PublicLayout><UnauthorizedPage /></PublicLayout>} />

      <Route
        path="/change-password"
        element={
          <ProtectedRoute allowPasswordChange>
            <PublicLayout><ChangePasswordPage /></PublicLayout>
          </ProtectedRoute>
        }
      />

      <Route
        path="/notifications"
        element={
          <ProtectedRoute allowedRoles={['STUDENT', 'TEACHER', 'ADMIN']}>
            <NotificationsPage />
          </ProtectedRoute>
        }
      />

      <Route
        path="/student/dashboard"
        element={
          <ProtectedRoute allowedRoles={['STUDENT']}>
            <StudentDashboardPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/student/subjects"
        element={
          <ProtectedRoute allowedRoles={['STUDENT']}>
            <StudentSubjectsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/student/profile"
        element={
          <ProtectedRoute allowedRoles={['STUDENT']}>
            <StudentProfilePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/student/timetable"
        element={
          <ProtectedRoute allowedRoles={['STUDENT']}>
            <StudentTimetablePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/student/attendance"
        element={
          <ProtectedRoute allowedRoles={['STUDENT']}>
            <StudentAttendancePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/student/attendance/corrections"
        element={
          <ProtectedRoute allowedRoles={['STUDENT']}>
            <StudentCorrectionsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/student/marks"
        element={
          <ProtectedRoute allowedRoles={['STUDENT']}>
            <StudentMarksPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/dashboard"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherDashboardPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/assignments"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherAssignmentsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/students"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherStudentsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/profile"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherProfilePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/timetable"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherTimetablePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/adjustments"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherAdjustmentsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/attendance"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherAttendancePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/attendance/session/:id"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherAttendanceRegisterPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/attendance/corrections"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherCorrectionsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/marks"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherMarksPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/marks/create"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherMarksCreatePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/marks/assessment/:id"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherGradebookPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/teacher/marks/assessment/:id/upload"
        element={
          <ProtectedRoute allowedRoles={['TEACHER']}>
            <TeacherMarksUploadPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/dashboard"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminDashboardPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/assessment-policies"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminAssessmentPoliciesPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/marks"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminMarksPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/marks/reports"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminMarksPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/marks/assessments"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminMarksPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/marks/audit"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminMarksPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/notifications"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminNotificationsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/announcements"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminNotificationsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/academics"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminAcademicsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/students"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminStudentsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/teachers"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminTeachersPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/assignments"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminAssignmentsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/timetable"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminTimetablePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/timetable/create"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminTimetableEditorPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/timetable/upload"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminTimetableUploadPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/adjustments"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminAdjustmentsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/timetable/:id"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminTimetableEditorPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/classrooms"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminClassroomsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/periods"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminPeriodsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/attendance"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminAttendancePage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/attendance/corrections"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminCorrectionsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/import"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminBulkImportPage />
          </ProtectedRoute>
        }
      />
      <Route path="/admin/bulk-import" element={<LegacyBulkImportRedirect />} />
      <Route
        path="/admin/accounts"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminAccountsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/setup"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminSetupPage />
          </ProtectedRoute>
        }
      />

      {/* Phase 1 Fictional UI Previews (preserved) */}
      <Route path="/preview/student" element={<StudentPreviewPage />} />
      <Route path="/preview/teacher" element={<TeacherPreviewPage />} />
      <Route path="/preview/admin" element={<AdminPreviewPage />} />
    </Routes>
    </RouteErrorBoundary>
  );
}
