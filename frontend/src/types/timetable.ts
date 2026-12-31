export type RoomType = 'CLASSROOM' | 'LABORATORY' | 'SEMINAR_HALL';
export type PeriodType = 'TEACHING' | 'BREAK';
export type TimetableStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
export type SubjectType = 'THEORY' | 'LABORATORY' | 'PROJECT' | 'ELECTIVE';

export const SUBJECT_TYPE_OPTIONS: SubjectType[] = [
  'THEORY',
  'LABORATORY',
  'PROJECT',
  'ELECTIVE',
];

export type ClassType =
  | 'LECTURE'
  | 'LAB'
  | 'TUTORIAL'
  | 'COUNSELING'
  | 'DEPARTMENT_ACTIVITY'
  | 'COMMUNITY_PROJECT';
export type DayOfWeek = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY';

export const CLASS_TYPE_OPTIONS: ClassType[] = [
  'LECTURE',
  'LAB',
  'TUTORIAL',
  'COUNSELING',
  'DEPARTMENT_ACTIVITY',
  'COMMUNITY_PROJECT',
];

export const ACTIVITY_CLASS_TYPES: ClassType[] = [
  'TUTORIAL',
  'COUNSELING',
  'DEPARTMENT_ACTIVITY',
  'COMMUNITY_PROJECT',
];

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
  archivedBy?: string | null;
  archivedAt?: string | null;
  archiveReason?: string | null;
  replacesVersionId?: string | null;
  replacedByVersionId?: string | null;
  dependentRecordCount?: number;
  deletable?: boolean;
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
  facultyAssignmentId: string | null;
  facultyId: string;
  teacherName: string;
  additionalFacultyAssignmentIds?: string[];
  coFacultyLabels?: string[];
  classroomId: string;
  roomCode: string;
  roomName: string;
  classType: ClassType;
  notes: string | null;
  facultyExemptConfirmed?: boolean;
  spanGroupId?: string | null;
  blockStartTime?: string | null;
  blockEndTime?: string | null;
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
  archivedTimetables?: number;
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
  facultyAssignmentId: string | null;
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
  adjusted?: boolean;
  adjustmentType?: string | null;
  originalLecturerName?: string | null;
  originalSubjectCode?: string | null;
  overrideDate?: string | null;
  coFacultyLabels?: string[];
  blockStartTime?: string | null;
  blockEndTime?: string | null;
}

export type AdjustmentType =
  | 'PERIOD_EXCHANGE'
  | 'TEMPORARY_SUBSTITUTE'
  | 'SUBJECT_REPLACEMENT'
  | 'RESCHEDULE'
  | 'LAB_EXCHANGE';

export type AdjustmentStatus =
  | 'PENDING'
  | 'ACCEPTED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'EXPIRED'
  | 'CONFLICTED';

export type AdjustmentApprovalMode = 'MUTUAL_ONLY' | 'MUTUAL_PLUS_ADMIN';

export interface ClassAdjustmentDto {
  id: string;
  adjustmentType: AdjustmentType;
  requestStatus: AdjustmentStatus;
  approvalMode: AdjustmentApprovalMode;
  requestingTeacherId: string;
  requestingFacultyId: string;
  requestingTeacherName: string;
  receivingTeacherId: string;
  receivingFacultyId: string;
  receivingTeacherName: string;
  sourceEntryId: string;
  sourceDate: string;
  sourcePeriodNumber: number;
  sourceStartTime: string;
  sourceEndTime: string;
  sourceSubjectCode: string;
  sourceSubjectName: string;
  departmentCode: string;
  semesterNumber: number;
  sectionName: string;
  targetEntryId: string | null;
  targetDate: string | null;
  targetSubjectCode: string | null;
  proposedPeriodId: string | null;
  proposedSubjectId: string | null;
  proposedSubjectCode: string | null;
  proposedClassroomId: string | null;
  spanPeriods: number;
  reason: string;
  requestingConsented: boolean;
  receivingConsented: boolean;
  adminApproved: boolean;
  adminDirected: boolean;
  decisionNote: string | null;
  conflictReason: string | null;
  expiresAt: string;
  createdAt: string;
  updatedAt: string;
}

export interface AdjustmentPolicyDto {
  approvalMode: AdjustmentApprovalMode;
  allowCrossSectionExchange: boolean;
  expiryHoursBeforeClass: number;
  updatedBy: string | null;
  updatedAt: string;
}

export interface AdminAdjustmentDashboardDto {
  pendingCount: number;
  acceptedCount: number;
  rejectedCount: number;
  conflictedCount: number;
  policy: AdjustmentPolicyDto;
}

export interface TeacherOptionDto {
  id: string;
  facultyId: string;
  fullName: string;
  departmentCode: string;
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
  additionalFacultyAssignmentIds?: string[];
  facultyTokens?: string[];
  classroomId: string | null;
  classType: ClassType | null;
  breakSlot: boolean;
  spanPeriods: number;
  facultyExemptConfirmed?: boolean;
  facultyExemptConfirmedBy?: string | null;
  periodTimingConfirmed?: boolean;
  matchStatus: ImportMatchStatus;
  confidenceNote: string | null;
  validationErrors: string[];
  resolvedByAdmin: boolean;
}

export interface UnresolvedItemDto {
  category: 'SUBJECT' | 'FACULTY' | 'CLASSROOM' | 'PERIOD';
  rawValue: string;
  secondaryHint: string | null;
  startTimeHint: string | null;
  endTimeHint: string | null;
  occurrenceCount: number;
  affectedEntryIds: string[];
}

export interface PeriodTimingMismatchDto {
  periodId: string;
  periodNumber: number;
  periodLabel: string;
  configuredStartTime: string;
  configuredEndTime: string;
  extractedStartTime: string;
  extractedEndTime: string;
  occurrenceCount: number;
  affectedEntryIds: string[];
}

export interface ActivityPolicyDto {
  classType: ClassType;
  allowWithoutFaculty: boolean;
  requiresAdminConfirmation: boolean;
  description: string | null;
  updatedBy: string | null;
  updatedAt: string;
}

export interface MatchedTeacherCandidateDto {
  teacherId: string;
  facultyId: string;
  fullName: string;
  departmentCode: string;
  matchType: string;
  alreadyAssignedToSubject: boolean;
}

export interface MissingAssignmentSuggestionDto {
  facultyToken: string;
  matchedTeacherId: string | null;
  matchedFacultyId: string | null;
  matchedTeacherName: string | null;
  matchType: string;
  subjectId: string;
  subjectCode: string;
  subjectName: string;
  occurrenceCount: number;
  affectedEntryIds: string[];
  candidates: MatchedTeacherCandidateDto[];
  readyToCreate: boolean;
}

export interface SubjectTimingIssueDto {
  subjectId: string;
  subjectCode: string;
  currentName: string;
}

export interface ActivityWithoutFacultyDto {
  classType: ClassType;
  subjectLabel: string;
  subjectId: string | null;
  allowWithoutFaculty: boolean;
  requiresAdminConfirmation: boolean;
  policyDescription: string | null;
  occurrenceCount: number;
  affectedEntryIds: string[];
}

export interface ImportResolutionSummaryDto {
  resolvedCount: number;
  uncertainCount: number;
  missingCount: number;
  conflictCount: number;
  breakCount: number;
  missingSubjects: UnresolvedItemDto[];
  missingFaculty: UnresolvedItemDto[];
  missingClassrooms: UnresolvedItemDto[];
  missingPeriods: UnresolvedItemDto[];
  periodTimingMismatches?: PeriodTimingMismatchDto[];
  missingAssignments?: MissingAssignmentSuggestionDto[];
  subjectTimingIssues?: SubjectTimingIssueDto[];
  activitiesWithoutFaculty?: ActivityWithoutFacultyDto[];
}

export interface ImportJobDetailDto {
  job: ImportJobSummaryDto;
  warnings: string[];
  entries: ImportEntryDto[];
  ocrEngineAvailable: boolean;
  resolutionSummary?: ImportResolutionSummaryDto;
}

export interface AutoSubjectActionDto {
  action: 'CREATE' | 'UPDATE_NAME' | 'LINK_EXISTING';
  existingSubjectId: string | null;
  subjectCode: string;
  subjectName: string;
  previousName: string | null;
  subjectType: SubjectType;
  credits: number;
  sourceAliases: string[];
  source: 'LEGEND' | 'EXISTING_DB' | 'ACTIVITY_TEMPLATE';
  needsConfirmation: boolean;
  note: string;
}

export interface AutoPeriodActionDto {
  action: 'CREATE' | 'UPDATE_TIMING' | 'REUSE';
  existingPeriodId: string | null;
  periodNumber: number;
  label: string;
  periodType: PeriodType;
  currentStartTime: string | null;
  currentEndTime: string | null;
  proposedStartTime: string;
  proposedEndTime: string;
  displayOrder: number;
  dependentTimetableEntries: number;
  needsConfirmation: boolean;
  note: string;
}

export interface AutoClassroomActionDto {
  action: 'CREATE' | 'REUSE';
  existingClassroomId: string | null;
  roomCode: string;
  roomName: string;
  building: string;
  roomType: RoomType;
  capacity: number;
  note: string;
}

export interface AutoAssignmentActionDto {
  action: 'CREATE' | 'REUSE' | 'UNRESOLVED';
  subjectCode: string;
  subjectId: string | null;
  subjectName: string;
  teacherId: string | null;
  facultyId: string | null;
  teacherName: string | null;
  sourceToken: string;
  matchType: string;
  saveAlias: boolean;
  jointFaculty: boolean;
  occurrenceCount: number;
  needsConfirmation: boolean;
  note: string;
}

export interface AutoActivityActionDto {
  classType: ClassType;
  rawLabel: string;
  proposedSubjectCode: string;
  proposedSubjectName: string;
  existingSubjectId: string | null;
  allowWithoutFaculty: boolean;
  confirmWithoutFaculty: boolean;
  hasLegendFaculty: boolean;
  matchedFacultyLabels: string[];
  occurrenceCount: number;
  affectedEntryIds: string[];
  note: string;
}

export interface AutoEntryCorrectionDto {
  entryId: string | null;
  rowIndex: number;
  dayOfWeek: DayOfWeek | null;
  rawPeriodText: string | null;
  newPeriodLabel: string | null;
  rawTimeText: string | null;
  currentStartTime: string | null;
  currentEndTime: string | null;
  newStartTime: string | null;
  newEndTime: string | null;
  rawSubjectText: string | null;
  resolvedSubjectCode: string | null;
  rawFacultyText: string | null;
  resolvedFacultyLabels: string[];
  classType: ClassType | null;
  spanPeriods: number;
  reason: string;
}

export interface AutoReplacedEntryDiffDto {
  entryId: string | null;
  rowIndex: number;
  dayOfWeek: DayOfWeek | null;
  oldPeriod: string | null;
  oldTime: string | null;
  oldSubject: string | null;
  oldStatus: string | null;
  wasResolvedByAdmin: boolean;
  newPeriod: string | null;
  newTime: string | null;
  newSubject: string | null;
  newFaculty: string | null;
  action: 'REPLACE_STALE' | 'PRESERVE_VALID' | 'REFRESH';
  reason: string;
}

export interface TimetableFacultyStatusDto {
  rawName: string;
  sourceTokens: string[];
  source: 'GRID' | 'LEGEND' | 'GRID_AND_LEGEND';
  subjectCodes: string[];
  occurrenceCount: number;
  status: 'REGISTERED' | 'MISSING' | 'AMBIGUOUS';
  matchType: string;
  matchedTeacherId: string | null;
  matchedFacultyId: string | null;
  matchedFullName: string | null;
  accountStatus: string | null;
  candidateOptions: MatchedTeacherCandidateDto[];
  missingSubjectAssignments: string[];
  jointFaculty: boolean;
  suggestedFirstName: string;
  suggestedLastName: string;
  suggestedDepartmentCode: string | null;
}

export interface TimetableFacultyContextDto {
  jobId: string;
  originalFilename: string;
  jobStatus: ImportJobStatus;
  academicYearId: string | null;
  academicYearLabel: string | null;
  departmentId: string | null;
  departmentCode: string | null;
  departmentName: string | null;
  semesterId: string | null;
  semesterNumber: number | null;
  sectionId: string | null;
  sectionName: string | null;
  effectiveFrom: string | null;
  effectiveTo: string | null;
  sourceDocumentRead: boolean;
  legendDetected: boolean;
  totalUniqueFaculty: number;
  registeredCount: number;
  missingCount: number;
  ambiguousCount: number;
  faculty: TimetableFacultyStatusDto[];
}

export interface AutoAssignFacultyResultDto {
  assignmentsCreated: number;
  assignmentsReused: number;
  aliasesCreated: number;
  ambiguousFaculty: TimetableFacultyStatusDto[];
  missingFaculty: TimetableFacultyStatusDto[];
  missingSubjectCodes: string[];
  jobDetail: ImportJobDetailDto;
}

export interface AutoResolveBlockerDto {
  category: string;
  label: string;
  reason: string;
  affectedEntryIds: string[];
}

export interface AutoResolvePreviewDto {
  jobId: string;
  sourceDocumentRead: boolean;
  legendDetected: boolean;
  legendEntryCount: number;
  headerPeriodCount: number;
  defaultRoom: string | null;
  campusTimezone: string;
  counsellors: string[];
  subjects: AutoSubjectActionDto[];
  periods: AutoPeriodActionDto[];
  classrooms: AutoClassroomActionDto[];
  assignments: AutoAssignmentActionDto[];
  activities: AutoActivityActionDto[];
  entryCorrections: AutoEntryCorrectionDto[];
  blockers: AutoResolveBlockerDto[];
  totalEntries: number;
  readyEntryCount: number;
  remainingBlockerCount: number;
  canPublishAfterApply: boolean;
  freshAnalysisUsed?: boolean;
  structuralCorruptionDetected?: boolean;
  staleAdminEntriesToReplace?: number;
  validAdminEntriesPreserved?: number;
  replacedEntryDiffs?: AutoReplacedEntryDiffDto[];
  faculty?: TimetableFacultyStatusDto[];
  existingFacultyCount?: number;
  missingFacultyCount?: number;
  ambiguousFacultyCount?: number;
}

export interface AutoResolveApplyResultDto {
  subjectsCreated: number;
  subjectsUpdated: number;
  periodsCreated: number;
  periodsUpdated: number;
  classroomsCreated: number;
  assignmentsCreated: number;
  assignmentsReused: number;
  aliasesCreated: number;
  aliasesUpdated: number;
  entriesCorrected: number;
  activitiesConfirmedWithoutFaculty: number;
  remainingBlockers: AutoResolveBlockerDto[];
  jobDetail: ImportJobDetailDto;
}
