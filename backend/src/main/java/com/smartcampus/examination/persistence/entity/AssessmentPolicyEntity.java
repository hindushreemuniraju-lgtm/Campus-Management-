package com.smartcampus.examination.persistence.entity;

import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.examination.domain.AbsentHandlingPolicy;
import com.smartcampus.examination.domain.CalculationStrategy;
import com.smartcampus.examination.domain.PolicyStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "assessment_policies")
public class AssessmentPolicyEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "policy_name", nullable = false, length = 120)
    private String policyName;

    @Column(name = "scheme_code", nullable = false, length = 40)
    private String schemeCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false)
    private AcademicYearEntity academicYear;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private DepartmentEntity department;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 20)
    private SubjectType subjectType;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_strategy", nullable = false, length = 30)
    private CalculationStrategy calculationStrategy;

    @Column(name = "best_n_count")
    private Integer bestNCount;

    @Column(name = "max_internal_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxInternalMarks;

    @Column(name = "minimum_pass_marks", precision = 6, scale = 2)
    private BigDecimal minimumPassMarks;

    @Column(name = "decimal_scale", nullable = false)
    private int decimalScale;

    @Enumerated(EnumType.STRING)
    @Column(name = "absent_handling", nullable = false, length = 30)
    private AbsentHandlingPolicy absentHandling;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "policy_status", nullable = false, length = 20)
    private PolicyStatus policyStatus;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    @Column(name = "activated_by", length = 64)
    private String activatedBy;

    @Column(name = "activated_at")
    private Instant activatedAt;

    protected AssessmentPolicyEntity() {
    }

    public AssessmentPolicyEntity(
            UUID id,
            String policyName,
            String schemeCode,
            AcademicYearEntity academicYear,
            DepartmentEntity department,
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
            String createdBy
    ) {
        this.id = id;
        this.policyName = policyName;
        this.schemeCode = schemeCode;
        this.academicYear = academicYear;
        this.department = department;
        this.subjectType = subjectType;
        this.versionNumber = versionNumber;
        this.calculationStrategy = calculationStrategy;
        this.bestNCount = bestNCount;
        this.maxInternalMarks = maxInternalMarks;
        this.minimumPassMarks = minimumPassMarks;
        this.decimalScale = decimalScale;
        this.absentHandling = absentHandling;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.policyStatus = PolicyStatus.DRAFT;
        this.createdBy = createdBy;
    }

    public UUID getId() { return id; }
    public String getPolicyName() { return policyName; }
    public String getSchemeCode() { return schemeCode; }
    public AcademicYearEntity getAcademicYear() { return academicYear; }
    public DepartmentEntity getDepartment() { return department; }
    public SubjectType getSubjectType() { return subjectType; }
    public int getVersionNumber() { return versionNumber; }
    public CalculationStrategy getCalculationStrategy() { return calculationStrategy; }
    public Integer getBestNCount() { return bestNCount; }
    public BigDecimal getMaxInternalMarks() { return maxInternalMarks; }
    public BigDecimal getMinimumPassMarks() { return minimumPassMarks; }
    public int getDecimalScale() { return decimalScale; }
    public AbsentHandlingPolicy getAbsentHandling() { return absentHandling; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public PolicyStatus getPolicyStatus() { return policyStatus; }
    public String getCreatedBy() { return createdBy; }
    public String getActivatedBy() { return activatedBy; }
    public Instant getActivatedAt() { return activatedAt; }

    public void updateDraft(
            String policyName,
            String schemeCode,
            CalculationStrategy calculationStrategy,
            Integer bestNCount,
            BigDecimal maxInternalMarks,
            BigDecimal minimumPassMarks,
            int decimalScale,
            AbsentHandlingPolicy absentHandling,
            LocalDate effectiveFrom,
            LocalDate effectiveTo
    ) {
        if (this.policyStatus != PolicyStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT assessment policies can be edited");
        }
        this.policyName = policyName;
        this.schemeCode = schemeCode;
        this.calculationStrategy = calculationStrategy;
        this.bestNCount = bestNCount;
        this.maxInternalMarks = maxInternalMarks;
        this.minimumPassMarks = minimumPassMarks;
        this.decimalScale = decimalScale;
        this.absentHandling = absentHandling;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
    }

    public void activate(String actor, Instant now) {
        this.policyStatus = PolicyStatus.ACTIVE;
        this.activatedBy = actor;
        this.activatedAt = now;
    }

    public void archive() {
        this.policyStatus = PolicyStatus.ARCHIVED;
    }
}
