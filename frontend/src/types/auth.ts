export type UserRole = 'STUDENT' | 'TEACHER' | 'ADMIN' | 'PRIMARY_ADMIN';
export type AccountStatus = 'PENDING_ACTIVATION' | 'ACTIVE' | 'TEMPORARILY_LOCKED' | 'DISABLED';

export interface UserSession {
  userId: string;
  loginIdentifier: string;
  roles: UserRole[];
  accountStatus: AccountStatus;
  mustChangePassword: boolean;
  studentId: string | null;
  teacherId: string | null;
  preferredPalette: string;
  preferredTheme: string;
}

export interface ImportPreviewSummary {
  batchId: string;
  filename: string;
  totalRows: number;
  validRows: number;
  invalidRows: number;
  status: 'PREVIEW' | 'COMMITTED' | 'EXPIRED' | 'FAILED';
  expiresAt: string;
}

export interface ImportRowDto {
  rowNumber: number;
  usn: string;
  firstName: string;
  lastName: string;
  departmentCode: string;
  academicYearLabel: string;
  semesterNumber: number | null;
  sectionName: string;
  valid: boolean;
  errorMessage: string | null;
}

export interface ImportCommitResult {
  batchId: string;
  importedCount: number;
  status: string;
  committedAt: string;
}

export interface AccountSummaryDto {
  userId: string;
  loginIdentifier: string;
  accountStatus: AccountStatus;
  mustChangePassword: boolean;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface AdminAccountDto {
  userId: string;
  loginIdentifier: string;
  email: string | null;
  primaryAdmin: boolean;
  roles: UserRole[];
  accountStatus: AccountStatus;
  mustChangePassword: boolean;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface AdminRosterResponse {
  maxAdmins: number;
  currentCount: number;
  callerIsPrimaryAdmin: boolean;
  admins: AdminAccountDto[];
}

export interface AuditLogEntry {
  id: string;
  actorIdentifier: string | null;
  targetUserId: string | null;
  eventType: string;
  outcome: string;
  details: string | null;
  createdAt: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}
