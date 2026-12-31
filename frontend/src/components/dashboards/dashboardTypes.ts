import type { StudentAttendanceSummaryDto } from '../../types/attendance';
import type { StudentMarksSummaryDto } from '../../types/examination';
import type { StudentTimetableResponse, TeacherTimetableResponse } from '../../types/timetable';

export interface ActiveEnrollmentView {
  departmentCode: string;
  departmentName: string;
  academicYearLabel: string;
  semesterNumber: number;
  sectionName: string;
  enrolledOn: string;
  active: boolean;
}

export interface StudentSubjectView {
  subjectCode: string;
  subjectName: string;
  credits: number;
  subjectType: string;
  lecturerName: string;
  facultyId: string;
}

export interface StudentProfileView {
  studentId: string;
  usn: string;
  fullName: string;
  email: string;
  mobileNumber: string;
  status: string;
  activeEnrollment: ActiveEnrollmentView | null;
  enrollmentHistory: ActiveEnrollmentView[];
}

export interface StudentDashboardData {
  profile: StudentProfileView;
  registeredSubjectsCount: number;
  subjects: StudentSubjectView[];
}

export interface StudentDashboardViewProps {
  data: StudentDashboardData;
  todaySchedule: StudentTimetableResponse | null;
  attendance: StudentAttendanceSummaryDto | null;
  marks: StudentMarksSummaryDto | null;
}

export interface TeacherProfileView {
  teacherId: string;
  facultyId: string;
  fullName: string;
  email: string;
  mobileNumber: string;
  departmentCode: string;
  departmentName: string;
  designation: string;
  status: string;
}

export interface TeacherAssignmentView {
  assignmentId: string;
  subjectCode: string;
  subjectName: string;
  credits: number;
  departmentCode: string;
  academicYearLabel: string;
  semesterNumber: number;
  sectionId: string;
  sectionName: string;
}

export interface TeacherDashboardData {
  profile: TeacherProfileView;
  assignedSubjectsCount: number;
  assignedSectionsCount: number;
  distinctAssignedStudentsCount: number;
  assignments: TeacherAssignmentView[];
}

export interface FacultyDashboardViewProps {
  data: TeacherDashboardData;
  todaySchedule: TeacherTimetableResponse | null;
}

export interface DistributionItem {
  label: string;
  count: number;
}

export interface AdminDashboardData {
  totalStudents: number;
  activeStudents: number;
  totalTeachers: number;
  activeDepartments: number;
  totalSubjects: number;
  pendingActivations: number;
  activeUserAccounts: number;
  disabledUserAccounts: number;
  recentRegistrations7Days: number;
  studentsByDepartment: DistributionItem[];
  studentsBySemester: DistributionItem[];
  accountsByStatus: DistributionItem[];
}

export interface AdminDashboardViewProps {
  data: AdminDashboardData;
}
