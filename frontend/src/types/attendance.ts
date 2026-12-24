export type AttendanceStatus = 'PRESENT' | 'ABSENT';
export type AttendanceSessionStatus = 'DRAFT' | 'SUBMITTED';

export interface EligibleClassDto {
  timetableEntryId: string;
  timetableVersionId: string;
  classDate: string;
  dayOfWeek: string;
  periodNumber: number;
  periodLabel: string;
  startTime: string;
  endTime: string;
  departmentCode: string;
  semesterNumber: number;
  sectionName: string;
  subjectCode: string;
  subjectName: string;
  classroomCode: string;
  enrolledStudentCount: number;
  existingSessionId: string | null;
  existingStatus: AttendanceSessionStatus | null;
}

export interface AttendanceRosterStudentDto {
  recordId: string;
  studentId: string;
  usn: string;
  studentName: string;
  originalStatus: AttendanceStatus | null;
  currentStatus: AttendanceStatus | null;
  originalMarkedAt: string | null;
}

export interface AttendanceSessionSummaryDto {
  id: string;
  timetableEntryId: string;
  classDate: string;
  academicYearLabel: string;
  departmentCode: string;
  semesterNumber: number;
  sectionName: string;
  subjectCode: string;
  subjectName: string;
  lecturerName: string;
  facultyId: string;
  startTime: string;
  endTime: string;
  sessionStatus: AttendanceSessionStatus;
  originalSubmittedAt: string | null;
  correctionDeadlineAt: string | null;
  submittedBy: string | null;
  version: number;
  totalStudents: number;
  presentCount: number;
  absentCount: number;
  unmarkedCount: number;
}

export interface AttendanceSessionDetailDto {
  session: AttendanceSessionSummaryDto;
  roster: AttendanceRosterStudentDto[];
}

export type AttendancePolicyBand =
  | 'NO_ATTENDANCE_RECORDED'
  | 'ATTENDANCE_SHORTAGE'
  | 'ELIGIBLE_CLOSE_TO_MINIMUM'
  | 'SAFE';

export interface SubjectAttendanceDto {
  subjectId: string;
  subjectCode: string;
  subjectName: string;
  totalSessions: number;
  presentSessions: number;
  absentSessions: number;
  percentage: number;
  belowThreshold: boolean;
  policyBand?: AttendancePolicyBand;
  statusLabel?: string;
  additionalClassesNeeded?: number | null;
  skippableClasses?: number | null;
}

export interface StudentAttendanceRecordDto {
  recordId: string;
  sessionId: string;
  classDate: string;
  startTime: string;
  endTime: string;
  subjectCode: string;
  subjectName: string;
  lecturerName: string;
  departmentCode: string;
  semesterNumber: number;
  sectionName: string;
  status: AttendanceStatus;
  originalSubmittedAt: string | null;
}

export interface StudentAttendanceSummaryDto {
  hasAttendance: boolean;
  totalConductedSessions: number;
  totalPresent: number;
  totalAbsent: number;
  overallPercentage: number;
  minimumThresholdPercentage: number;
  belowThreshold: boolean;
  hasSubjectShortage?: boolean;
  shortageSubjectsCount?: number;
  policyBand?: AttendancePolicyBand;
  statusLabel?: string;
  additionalClassesNeeded?: number | null;
  skippableClasses?: number | null;
  subjects: SubjectAttendanceDto[];
  recentRecords: StudentAttendanceRecordDto[];
}

export interface DepartmentAttendanceSummaryDto {
  departmentCode: string;
  totalRecords: number;
  presentRecords: number;
  percentage: number;
}

export interface AdminAttendanceOverviewDto {
  submittedSessions: number;
  draftSessions: number;
  totalSubmittedStudentMarks: number;
  lowAttendanceStudentsCount: number;
  minimumThresholdPercentage: number;
  byDepartment: DepartmentAttendanceSummaryDto[];
}

export interface AdminStudentAttendanceReportRowDto {
  studentId: string;
  usn: string;
  studentName: string;
  totalSessions: number;
  presentSessions: number;
  absentSessions: number;
  percentage: number;
  belowThreshold: boolean;
  hasSubjectShortage?: boolean;
  shortageSubjectsCount?: number;
  policyBand?: AttendancePolicyBand;
  statusLabel?: string;
}
