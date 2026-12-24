package com.smartcampus.examination.dto;

import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.examination.domain.AbsentHandlingPolicy;
import com.smartcampus.examination.domain.AssessmentStatus;
import com.smartcampus.examination.domain.CalculationStrategy;
import com.smartcampus.examination.domain.ComponentType;
import com.smartcampus.examination.domain.MarkResultStatus;
import com.smartcampus.examination.domain.MarksUploadBatchStatus;
import com.smartcampus.examination.domain.PolicyStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ExaminationDtos {

    private ExaminationDtos() {
    }

    // --- Assessment Policies ---
    public record AssessmentComponentRequest(
            @NotBlank @Size(max = 30) String componentCode,
            @NotBlank @Size(max = 100) String componentName,
            @NotNull ComponentType componentType,
            @NotNull @DecimalMin("0.01") BigDecimal maxRawMarks,
            BigDecimal weightPercentage,
            BigDecimal convertedMaxMarks,
            boolean requiredComponent,
            @Min(1) int displayOrder
    ) {}

    public record CreateAssessmentPolicyRequest(
            @NotBlank @Size(max = 120) String policyName,
            @NotBlank @Size(max = 40) String schemeCode,
            @NotNull UUID academicYearId,
            UUID departmentId,
            @NotNull SubjectType subjectType,
            @NotNull CalculationStrategy calculationStrategy,
            Integer bestNCount,
            @NotNull @DecimalMin("0.01") BigDecimal maxInternalMarks,
            BigDecimal minimumPassMarks,
            @Min(0) @Max(2) int decimalScale,
            @NotNull AbsentHandlingPolicy absentHandling,
            @NotNull LocalDate effectiveFrom,
            LocalDate effectiveTo,
            @NotEmpty @Valid List<AssessmentComponentRequest> components
    ) {}

    public record UpdateAssessmentPolicyRequest(
            @NotBlank @Size(max = 120) String policyName,
            @NotBlank @Size(max = 40) String schemeCode,
            @NotNull CalculationStrategy calculationStrategy,
            Integer bestNCount,
            @NotNull @DecimalMin("0.01") BigDecimal maxInternalMarks,
            BigDecimal minimumPassMarks,
            @Min(0) @Max(2) int decimalScale,
            @NotNull AbsentHandlingPolicy absentHandling,
            @NotNull LocalDate effectiveFrom,
            LocalDate effectiveTo,
            @NotEmpty @Valid List<AssessmentComponentRequest> components
    ) {}

    public record AssessmentComponentDto(
            UUID id,
            String componentCode,
            String componentName,
            ComponentType componentType,
            BigDecimal maxRawMarks,
            BigDecimal weightPercentage,
            BigDecimal convertedMaxMarks,
            boolean requiredComponent,
            int displayOrder
    ) {}

    public record AssessmentPolicyDto(
            UUID id,
            String policyName,
            String schemeCode,
            UUID academicYearId,
            String academicYearLabel,
            UUID departmentId,
            String departmentCode,
            SubjectType subjectType,
            int versionNumber,
            CalculationStrategy calculationStrategy,
            Integer bestNCount,
            BigDecimal maxInternalMarks,
            BigDecimal minimumPassMarks,
            int decimalScale,
            AbsentHandlingPolicy absentHandling,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            PolicyStatus policyStatus,
            String createdBy,
            String activatedBy,
            Instant activatedAt,
            List<AssessmentComponentDto> components
    ) {}

    public record PolicyPreviewSampleInput(
            @NotBlank String componentCode,
            BigDecimal rawMarks,
            boolean absent
    ) {}

    public record PolicyCalculationPreviewDto(
            boolean policyComplete,
            BigDecimal calculatedInternalMarks,
            BigDecimal maxInternalMarks,
            Boolean meetsMinimumPassMarks,
            String explanation
    ) {}

    // --- Teacher Assessment & Gradebook ---
    public record CreateAssessmentRequest(
            @NotNull UUID facultyAssignmentId,
            UUID componentId,
            @NotBlank @Size(max = 150) String assessmentTitle,
            @NotNull LocalDate assessmentDate,
            @NotNull @DecimalMin("0.01") BigDecimal maxMarks,
            @Size(max = 500) String description
    ) {}

    public record MarkEntryItem(
            @NotNull UUID studentId,
            @NotNull MarkResultStatus resultStatus,
            BigDecimal rawMarks,
            @Size(max = 300) String remarks
    ) {}

    public record SaveDraftMarksRequest(
            @NotNull Long version,
            @NotEmpty @Valid List<MarkEntryItem> marks
    ) {}

    public record PublishAssessmentRequest(
            @NotNull Long version
    ) {}

    public record AmendPublishedMarkRequest(
            @NotNull UUID assessmentMarkId,
            @NotNull MarkResultStatus newStatus,
            BigDecimal newMarks,
            @NotBlank @Size(min = 5, max = 500) String reason,
            @Size(max = 300) String remarks
    ) {}

    public record AssessmentSummaryDto(
            UUID id,
            UUID facultyAssignmentId,
            String subjectCode,
            String subjectName,
            SubjectType subjectType,
            String academicYearLabel,
            String departmentCode,
            int semesterNumber,
            String sectionName,
            String lecturerName,
            String facultyId,
            UUID policyId,
            String policyName,
            String componentCode,
            String componentName,
            String assessmentTitle,
            LocalDate assessmentDate,
            BigDecimal maxMarks,
            String description,
            AssessmentStatus assessmentStatus,
            long version,
            long totalStudents,
            long scoredCount,
            long absentCount,
            long unmarkedCount,
            BigDecimal averageScoredMarks,
            BigDecimal highestScoredMarks,
            BigDecimal lowestScoredMarks,
            Instant publishedAt,
            String publishedBy
    ) {}

    public record GradebookRowDto(
            UUID markId,
            UUID studentId,
            String usn,
            String studentName,
            MarkResultStatus resultStatus,
            BigDecimal rawMarks,
            BigDecimal percentage,
            MarkResultStatus originalPublishedStatus,
            BigDecimal originalPublishedMarks,
            String remarks,
            long version
    ) {}

    public record AssessmentDetailDto(
            AssessmentSummaryDto assessment,
            List<GradebookRowDto> roster
    ) {}

    public record AssessmentValidationResultDto(
            boolean readyToPublish,
            long totalStudents,
            long scoredCount,
            long absentCount,
            long unmarkedCount,
            List<String> blockingErrors
    ) {}

    // --- Bulk Marks Upload ---
    public record MarksImportRowPreviewDto(
            int rowNumber,
            String usn,
            String studentName,
            MarkResultStatus resultStatus,
            BigDecimal rawMarks,
            String remarks,
            boolean valid,
            String errorMessage
    ) {}

    public record MarksUploadPreviewDto(
            UUID batchId,
            UUID assessmentId,
            String originalFilename,
            int totalRows,
            int validRows,
            int invalidRows,
            MarksUploadBatchStatus batchStatus,
            Instant expiresAt,
            List<MarksImportRowPreviewDto> rows
    ) {}

    // --- Student Marks Portal ---
    public record StudentPublishedAssessmentDto(
            UUID markId,
            UUID assessmentId,
            String subjectCode,
            String subjectName,
            String componentCode,
            String componentName,
            String assessmentTitle,
            LocalDate assessmentDate,
            BigDecimal maxMarks,
            MarkResultStatus resultStatus,
            BigDecimal rawMarks,
            BigDecimal percentage,
            String remarks,
            Instant publishedAt,
            boolean amended,
            BigDecimal originalPublishedMarks,
            MarkResultStatus originalPublishedStatus
    ) {}

    public record StudentSubjectMarksSummaryDto(
            UUID subjectId,
            String subjectCode,
            String subjectName,
            SubjectType subjectType,
            boolean policyConfigured,
            String policyName,
            String schemeCode,
            CalculationStrategy calculationStrategy,
            boolean calculationComplete,
            boolean provisional,
            BigDecimal calculatedInternalMarks,
            BigDecimal maxInternalMarks,
            String calculationExplanation,
            List<StudentPublishedAssessmentDto> assessments
    ) {}

    public record StudentMarksSummaryDto(
            boolean hasPublishedMarks,
            long publishedAssessmentsCount,
            long scoredAssessmentsCount,
            long absentAssessmentsCount,
            BigDecimal overallAveragePercentage,
            List<StudentSubjectMarksSummaryDto> subjects,
            List<StudentPublishedAssessmentDto> recentMarks
    ) {}

    // --- Admin Reports & Audit ---
    public record DepartmentMarksSummaryDto(
            String departmentCode,
            long totalMarks,
            long scoredMarks,
            long absentMarks,
            BigDecimal averagePercentage
    ) {}

    public record AdminMarksOverviewDto(
            long draftAssessments,
            long publishedAssessments,
            long activePolicies,
            long totalPublishedStudentMarks,
            long totalAmendments,
            List<DepartmentMarksSummaryDto> byDepartment
    ) {}

    public record AdminStudentMarksReportRowDto(
            UUID studentId,
            String usn,
            String studentName,
            long totalAssessments,
            long scoredAssessments,
            long absentAssessments,
            BigDecimal averagePercentage
    ) {}

    public record MarksAmendmentAuditDto(
            UUID id,
            UUID assessmentId,
            String assessmentTitle,
            String subjectCode,
            String usn,
            String studentName,
            String lecturerName,
            MarkResultStatus previousStatus,
            BigDecimal previousMarks,
            MarkResultStatus newStatus,
            BigDecimal newMarks,
            String amendmentReason,
            String amendedBy,
            Instant amendedAt
    ) {}
}
