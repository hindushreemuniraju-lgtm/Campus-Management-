export type PolicyStatus = 'DRAFT' | 'ACTIVE' | 'ARCHIVED';
export type CalculationStrategy =
  | 'SUM_OF_COMPONENTS'
  | 'WEIGHTED_SUM'
  | 'AVERAGE_OF_COMPONENTS'
  | 'BEST_N_AVERAGE'
  | 'SCALED_SUM';
export type AbsentHandlingPolicy =
  | 'TREAT_AS_ZERO_IN_AGGREGATE'
  | 'EXCLUDE_FROM_AVERAGE'
  | 'REQUIRE_ALL_COMPONENTS';
export type ComponentType =
  | 'INTERNAL_TEST'
  | 'ASSIGNMENT'
  | 'QUIZ'
  | 'LABORATORY'
  | 'SEMINAR'
  | 'OTHER';
export type AssessmentStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
export type MarkResultStatus = 'UNMARKED' | 'SCORED' | 'ABSENT';
export type MarksUploadBatchStatus = 'PREVIEWED' | 'CONFIRMED' | 'EXPIRED';

export interface AssessmentComponentDto {
  id: string;
  componentCode: string;
  componentName: string;
  componentType: ComponentType;
  maxRawMarks: number;
  weightPercentage: number | null;
  convertedMaxMarks: number | null;
  requiredComponent: boolean;
  displayOrder: number;
}

export interface AssessmentPolicyDto {
  id: string;
  policyName: string;
  schemeCode: string;
  academicYearId: string;
  academicYearLabel: string;
  departmentId: string | null;
  departmentCode: string | null;
  subjectType: 'THEORY' | 'LABORATORY' | 'PROJECT' | 'ELECTIVE';
  versionNumber: number;
  calculationStrategy: CalculationStrategy;
  bestNCount: number | null;
  maxInternalMarks: number;
  minimumPassMarks: number | null;
  decimalScale: number;
  absentHandling: AbsentHandlingPolicy;
  effectiveFrom: string;
  effectiveTo: string | null;
  policyStatus: PolicyStatus;
  createdBy: string;
  activatedBy: string | null;
  activatedAt: string | null;
  components: AssessmentComponentDto[];
}

export interface PolicyCalculationPreviewDto {
  policyComplete: boolean;
  calculatedInternalMarks: number | null;
  maxInternalMarks: number | null;
  meetsMinimumPassMarks: boolean | null;
  explanation: string;
}

export interface AssessmentSummaryDto {
  id: string;
  facultyAssignmentId: string;
  subjectCode: string;
  subjectName: string;
  subjectType: string;
  academicYearLabel: string;
  departmentCode: string;
  semesterNumber: number;
  sectionName: string;
  lecturerName: string;
  facultyId: string;
  policyId: string | null;
  policyName: string | null;
  componentCode: string | null;
  componentName: string | null;
  assessmentTitle: string;
  assessmentDate: string;
  maxMarks: number;
  description: string | null;
  assessmentStatus: AssessmentStatus;
  version: number;
  totalStudents: number;
  scoredCount: number;
  absentCount: number;
  unmarkedCount: number;
  averageScoredMarks: number | null;
  highestScoredMarks: number | null;
  lowestScoredMarks: number | null;
  publishedAt: string | null;
  publishedBy: string | null;
}

export interface GradebookRowDto {
  markId: string;
  studentId: string;
  usn: string;
  studentName: string;
  resultStatus: MarkResultStatus;
  rawMarks: number | null;
  percentage: number | null;
  originalPublishedStatus: MarkResultStatus | null;
  originalPublishedMarks: number | null;
  remarks: string | null;
  version: number;
}

export interface AssessmentDetailDto {
  assessment: AssessmentSummaryDto;
  roster: GradebookRowDto[];
}

export interface AssessmentValidationResultDto {
  readyToPublish: boolean;
  totalStudents: number;
  scoredCount: number;
  absentCount: number;
  unmarkedCount: number;
  blockingErrors: string[];
}

export interface MarksImportRowPreviewDto {
  rowNumber: number;
  usn: string;
  studentName: string;
  resultStatus: MarkResultStatus | null;
  rawMarks: number | null;
  remarks: string | null;
  valid: boolean;
  errorMessage: string | null;
}

export interface MarksUploadPreviewDto {
  batchId: string;
  assessmentId: string;
  originalFilename: string;
  totalRows: number;
  validRows: number;
  invalidRows: number;
  batchStatus: MarksUploadBatchStatus;
  expiresAt: string;
  rows: MarksImportRowPreviewDto[];
}

export interface StudentPublishedAssessmentDto {
  markId: string;
  assessmentId: string;
  subjectCode: string;
  subjectName: string;
  componentCode: string | null;
  componentName: string | null;
  assessmentTitle: string;
  assessmentDate: string;
  maxMarks: number;
  resultStatus: MarkResultStatus;
  rawMarks: number | null;
  percentage: number | null;
  remarks: string | null;
  publishedAt: string | null;
  amended: boolean;
  originalPublishedMarks: number | null;
  originalPublishedStatus: MarkResultStatus | null;
}

export interface StudentSubjectMarksSummaryDto {
  subjectId: string;
  subjectCode: string;
  subjectName: string;
  subjectType: string;
  policyConfigured: boolean;
  policyName: string | null;
  schemeCode: string | null;
  calculationStrategy: CalculationStrategy | null;
  calculationComplete: boolean;
  provisional: boolean;
  calculatedInternalMarks: number | null;
  maxInternalMarks: number | null;
  calculationExplanation: string;
  assessments: StudentPublishedAssessmentDto[];
}

export interface StudentMarksSummaryDto {
  hasPublishedMarks: boolean;
  publishedAssessmentsCount: number;
  scoredAssessmentsCount: number;
  absentAssessmentsCount: number;
  overallAveragePercentage: number;
  subjects: StudentSubjectMarksSummaryDto[];
  recentMarks: StudentPublishedAssessmentDto[];
}

export interface DepartmentMarksSummaryDto {
  departmentCode: string;
  totalMarks: number;
  scoredMarks: number;
  absentMarks: number;
  averagePercentage: number;
}

export interface AdminMarksOverviewDto {
  draftAssessments: number;
  publishedAssessments: number;
  activePolicies: number;
  totalPublishedStudentMarks: number;
  totalAmendments: number;
  byDepartment: DepartmentMarksSummaryDto[];
}

export interface AdminStudentMarksReportRowDto {
  studentId: string;
  usn: string;
  studentName: string;
  totalAssessments: number;
  scoredAssessments: number;
  absentAssessments: number;
  averagePercentage: number;
}

export interface MarksAmendmentAuditDto {
  id: string;
  assessmentId: string;
  assessmentTitle: string;
  subjectCode: string;
  usn: string;
  studentName: string;
  lecturerName: string;
  previousStatus: MarkResultStatus;
  previousMarks: number | null;
  newStatus: MarkResultStatus;
  newMarks: number | null;
  amendmentReason: string;
  amendedBy: string;
  amendedAt: string;
}
