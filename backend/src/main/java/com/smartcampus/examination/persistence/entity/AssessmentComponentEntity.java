package com.smartcampus.examination.persistence.entity;

import com.smartcampus.common.persistence.entity.BaseAuditableEntity;
import com.smartcampus.examination.domain.ComponentType;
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
import java.util.UUID;

@Entity
@Table(name = "assessment_components")
public class AssessmentComponentEntity extends BaseAuditableEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private AssessmentPolicyEntity policy;

    @Column(name = "component_code", nullable = false, length = 30)
    private String componentCode;

    @Column(name = "component_name", nullable = false, length = 100)
    private String componentName;

    @Enumerated(EnumType.STRING)
    @Column(name = "component_type", nullable = false, length = 30)
    private ComponentType componentType;

    @Column(name = "max_raw_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxRawMarks;

    @Column(name = "weight_percentage", precision = 6, scale = 2)
    private BigDecimal weightPercentage;

    @Column(name = "converted_max_marks", precision = 6, scale = 2)
    private BigDecimal convertedMaxMarks;

    @Column(name = "required_component", nullable = false)
    private boolean requiredComponent;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected AssessmentComponentEntity() {
    }

    public AssessmentComponentEntity(
            UUID id,
            AssessmentPolicyEntity policy,
            String componentCode,
            String componentName,
            ComponentType componentType,
            BigDecimal maxRawMarks,
            BigDecimal weightPercentage,
            BigDecimal convertedMaxMarks,
            boolean requiredComponent,
            int displayOrder
    ) {
        this.id = id;
        this.policy = policy;
        this.componentCode = componentCode;
        this.componentName = componentName;
        this.componentType = componentType;
        this.maxRawMarks = maxRawMarks;
        this.weightPercentage = weightPercentage;
        this.convertedMaxMarks = convertedMaxMarks;
        this.requiredComponent = requiredComponent;
        this.displayOrder = displayOrder;
    }

    public UUID getId() { return id; }
    public AssessmentPolicyEntity getPolicy() { return policy; }
    public String getComponentCode() { return componentCode; }
    public String getComponentName() { return componentName; }
    public ComponentType getComponentType() { return componentType; }
    public BigDecimal getMaxRawMarks() { return maxRawMarks; }
    public BigDecimal getWeightPercentage() { return weightPercentage; }
    public BigDecimal getConvertedMaxMarks() { return convertedMaxMarks; }
    public boolean isRequiredComponent() { return requiredComponent; }
    public int getDisplayOrder() { return displayOrder; }
}
