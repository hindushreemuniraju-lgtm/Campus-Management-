import type { AttendanceStatus } from './attendance';

export type CorrectionRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'EXPIRED';
export type CorrectionOrigin = 'STUDENT_REQUEST' | 'LECTURER_DIRECT';

export interface CorrectionRequestViewDto {
  id: string;
  attendanceRecordId: string;
  sessionId: string;
  studentId: string;
  studentName: string;
  usn: string;
  subjectCode: string;
  subjectName: string;
  departmentCode: string;
  semesterNumber: number;
  sectionName: string;
  classDate: string;
  startTime: string;
  endTime: string;
  lecturerName: string;
  facultyId: string;
  originalStatus: AttendanceStatus;
  currentStatus: AttendanceStatus;
  requestedStatus: AttendanceStatus;
  studentExplanation: string;
  requestStatus: CorrectionRequestStatus;
  originalSubmittedAt: string;
  correctionDeadlineAt: string;
  serverNow: string;
  locked: boolean;
  createdAt: string;
  reviewedAt: string | null;
  decisionReason: string | null;
  expiredAt: string | null;
}

export interface CorrectionAuditViewDto {
  id: string;
  attendanceRecordId: string;
  attendanceSessionId: string;
  correctionRequestId: string | null;
  studentName: string;
  usn: string;
  subjectCode: string;
  subjectName: string;
  departmentCode: string;
  sectionName: string;
  classDate: string;
  lecturerName: string;
  facultyId: string;
  previousStatus: AttendanceStatus;
  newStatus: AttendanceStatus;
  originalSubmittedAt: string;
  correctionDeadlineAt: string;
  correctedAt: string;
  correctionReason: string;
  correctionOrigin: CorrectionOrigin;
  correlationId: string | null;
}

export interface AdminCorrectionOverviewDto {
  totalRequests: number;
  pendingRequests: number;
  approvedRequests: number;
  rejectedRequests: number;
  expiredRequests: number;
  directCorrections: number;
}
