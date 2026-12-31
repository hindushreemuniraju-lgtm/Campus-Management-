package com.smartcampus.timetable.persistence.entity;

import com.smartcampus.timetable.domain.AdjustmentApprovalMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "class_adjustment_policies")
public class ClassAdjustmentPolicyEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_mode", nullable = false, length = 40)
    private AdjustmentApprovalMode approvalMode = AdjustmentApprovalMode.MUTUAL_ONLY;

    @Column(name = "allow_cross_section_exchange", nullable = false)
    private boolean allowCrossSectionExchange;

    @Column(name = "expiry_hours_before_class", nullable = false)
    private int expiryHoursBeforeClass = 1;

    @Column(name = "updated_by", length = 64)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ClassAdjustmentPolicyEntity() {
    }

    public ClassAdjustmentPolicyEntity(
            UUID id,
            AdjustmentApprovalMode approvalMode,
            boolean allowCrossSectionExchange,
            int expiryHoursBeforeClass,
            String updatedBy,
            Instant updatedAt
    ) {
        this.id = id;
        this.approvalMode = approvalMode;
        this.allowCrossSectionExchange = allowCrossSectionExchange;
        this.expiryHoursBeforeClass = expiryHoursBeforeClass;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public AdjustmentApprovalMode getApprovalMode() { return approvalMode; }
    public void setApprovalMode(AdjustmentApprovalMode approvalMode) { this.approvalMode = approvalMode; }
    public boolean isAllowCrossSectionExchange() { return allowCrossSectionExchange; }
    public void setAllowCrossSectionExchange(boolean allowCrossSectionExchange) { this.allowCrossSectionExchange = allowCrossSectionExchange; }
    public int getExpiryHoursBeforeClass() { return expiryHoursBeforeClass; }
    public void setExpiryHoursBeforeClass(int expiryHoursBeforeClass) { this.expiryHoursBeforeClass = expiryHoursBeforeClass; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
