export type RoomType = 'CLASSROOM' | 'LABORATORY' | 'SEMINAR_HALL';
export type PeriodType = 'TEACHING' | 'BREAK';
export type TimetableStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
export type ClassType = 'LECTURE' | 'LAB' | 'TUTORIAL';
export type DayOfWeek = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY';

export const TEACHING_DAYS: DayOfWeek[] = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
];

export interface ClassroomDto {
  id: string;
  roomCode: string;
  roomName: string;
  building: string;
  roomType: RoomType;
  capacity: number;
  active: boolean;
}

export interface PeriodDto {
  id: string;
  periodNumber: number;
  label: string;
  startTime: string;
  endTime: string;
  periodType: PeriodType;
  displayOrder: number;
  active: boolean;
}

export interface TimetableSummaryDto {
  id: string;
  academicYearId: string;
  academicYearLabel: string;
  departmentId: string;
  departmentCode: string;
  semesterId: string;
  semesterNumber: number;
  sectionId: string;
  sectionName: string;
  versionNumber: number;
  effectiveFrom: string;
  effectiveTo: string;
  status: TimetableStatus;
  createdBy: string;
  publishedBy: string | null;
  publishedAt: string | null;
  entryCount: number;
}

export interface TimetableEntryDto {
  id: string;
  dayOfWeek: DayOfWeek;
  periodId: string;
  periodNumber: number;
  periodLabel: string;
  startTime: string;
  endTime: string;
  subjectId: string;
  subjectCode: string;
  subjectName: string;
  facultyAssignmentId: string;
  facultyId: string;
  teacherName: string;
  classroomId: string;
  roomCode: string;
  roomName: string;
  classType: ClassType;
  notes: string | null;
}

export interface TimetableDetailDto {
  summary: TimetableSummaryDto;
  entries: TimetableEntryDto[];
  periods: PeriodDto[];
}

export interface TimetableConflictDto {
  conflictType: string;
  dayOfWeek: DayOfWeek;
  startTime: string;
  endTime: string;
  message: string;
  conflictingEntryId: string | null;
}

export interface TimetableValidationResultDto {
  valid: boolean;
  conflicts: TimetableConflictDto[];
}

export interface UploadBatchDto {
  id: string;
  originalFilename: string;
  uploadedBy: string;
  uploadedAt: string;
  totalRows: number;
  validRows: number;
  invalidRows: number;
  batchStatus: 'PREVIEWED' | 'CONFIRMED' | 'FAILED';
  validationSummary: string | null;
  timetableVersionId: string | null;
}

export interface TimetableOverviewDto {
  publishedTimetables: number;
  draftTimetables: number;
  configuredClassrooms: number;
  scheduledClasses: number;
  recentUploads: UploadBatchDto[];
}

export interface TimetableUploadRowErrorDto {
  rowNumber: number;
  field: string;
  message: string;
}

export interface UploadPreviewRowDto {
  rowNumber: number;
  dayOfWeek: DayOfWeek;
  periodNumber: number;
  subjectCode: string;
  facultyId: string;
  classroomCode: string;
  classType: ClassType;
}

export interface TimetableUploadPreviewDto {
  batchId: string;
  filename: string;
  totalRows: number;
  validRows: number;
  invalidRows: number;
  readyToConfirm: boolean;
  errors: TimetableUploadRowErrorDto[];
  conflicts: TimetableConflictDto[];
  previewEntries: UploadPreviewRowDto[];
}

export interface ScheduleSlotDto {
  timetableEntryId: string;
  timetableVersionId: string;
  facultyAssignmentId: string;
  dayOfWeek: DayOfWeek;
  periodNumber: number;
  periodLabel: string;
  periodType: PeriodType;
  startTime: string;
  endTime: string;
  subjectCode: string;
  subjectName: string;
  classType: ClassType;
  classroomCode: string;
  classroomName: string;
  building: string;
  lecturerName: string;
  facultyId: string;
  departmentCode: string;
  semesterNumber: number;
  sectionName: string;
  currentClass: boolean;
  upcomingClass: boolean;
}

export interface TeacherTimetableResponse {
  weekStart: string;
  weekEnd: string;
  today: string;
  totalWeeklyHours: number;
  currentClass: ScheduleSlotDto | null;
  nextClass: ScheduleSlotDto | null;
  slots: ScheduleSlotDto[];
  periods: PeriodDto[];
}

export interface StudentTimetableResponse {
  published: boolean;
  departmentCode: string | null;
  academicYearLabel: string | null;
  semesterNumber: number;
  sectionName: string | null;
  effectiveFrom: string | null;
  effectiveTo: string | null;
  weekStart: string;
  weekEnd: string;
  today: string;
  currentClass: ScheduleSlotDto | null;
  nextClass: ScheduleSlotDto | null;
  slots: ScheduleSlotDto[];
  periods: PeriodDto[];
}


export type ImportSourceFormat = 'PDF' | 'PNG' | 'JPEG' | 'WEBP' | 'XLSX' | 'CSV';
export type ImportJobStatus =
  | 'UPLOADED'
  | 'PROCESSING'
  | 'REVIEW_REQUIRED'
  | 'READY_TO_PUBLISH'
  | 'FAILED'
  | 'PUBLISHED'
  | 'CANCELLED'
  | 'EXPIRED';
export type ImportMatchStatus =
  | 'EXACT_MATCH'
  | 'SUGGESTED_MATCH'
  | 'UNRECOGNIZED'
  | 'MISSING_REQUIRED'
  | 'CONFLICT'
  | 'BREAK_IGNORED';

export interface ImportJobSummaryDto {
  id: string;
  originalFilename: string;
  sourceFormat: ImportSourceFormat;
  fileSizeBytes: number;
  pageCount: number;
  selectedPages: string | null;
  extractionMethod: string | null;
  jobStatus: ImportJobStatus;
  progressPercent: number;
  extractedInstitutionName: string | null;
  academicYearId: string | null;
  departmentId: string | null;
  semesterId: string | null;
  sectionId: string | null;
  effectiveFrom: string | null;
  effectiveTo: string | null;
  timetableVersionId: string | null;
  errorCode: string | null;
  errorMessage: string | null;
  createdBy: string;
  createdAt: string;
  expiresAt: string;
}

export interface ImportEntryDto {
  id: string;
  rowIndex: number;
  pageNumber: number;
  rawDayText: string | null;
  rawPeriodText: string | null;
  rawTimeText: string | null;
  rawSubjectText: string | null;
  rawFacultyText: string | null;
  rawRoomText: string | null;
  rawClassTypeText: string | null;
  dayOfWeek: DayOfWeek | null;
  periodId: string | null;
  startTime: string | null;
  endTime: string | null;
  subjectId: string | null;
  facultyAssignmentId: string | null;
  classroomId: string | null;
  classType: ClassType | null;
  breakSlot: boolean;
  spanPeriods: number;
  matchStatus: ImportMatchStatus;
  confidenceNote: string | null;
  validationErrors: string[];
  resolvedByAdmin: boolean;
}

export interface ImportJobDetailDto {
  job: ImportJobSummaryDto;
  warnings: string[];
  entries: ImportEntryDto[];
  ocrEngineAvailable: boolean;
}
