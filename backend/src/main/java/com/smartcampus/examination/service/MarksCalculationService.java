package com.smartcampus.examination.service;

import com.smartcampus.common.util.MarksCalculator;
import com.smartcampus.examination.domain.AbsentHandlingPolicy;
import com.smartcampus.examination.domain.CalculationStrategy;
import com.smartcampus.examination.domain.MarkResultStatus;
import com.smartcampus.examination.dto.ExaminationDtos.PolicyCalculationPreviewDto;
import com.smartcampus.examination.persistence.entity.AssessmentComponentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentPolicyEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Policy-driven BigDecimal marks calculation engine.
 * Never fabricates official totals when no policy is configured or required components are missing.
 */
@Service
public class MarksCalculationService {

    public record ComponentScoreInput(
            UUID componentId,
            String componentCode,
            MarkResultStatus status,
            BigDecimal rawMarks
    ) {}

    public PolicyCalculationPreviewDto calculateForPolicy(
            AssessmentPolicyEntity policy,
            List<AssessmentComponentEntity> components,
            Map<String, ComponentScoreInput> inputsByCode
    ) {
        if (policy == null) {
            return new PolicyCalculationPreviewDto(
                    false, null, null, null, "Assessment Policy Not Configured");
        }
        if (components == null || components.isEmpty()) {
            return new PolicyCalculationPreviewDto(
                    false, null, policy.getMaxInternalMarks(), null, "Policy has no configured components");
        }

        int scale = policy.getDecimalScale();
        List<BigDecimal> effectiveScores = new ArrayList<>();
        List<AssessmentComponentEntity> includedComponents = new ArrayList<>();

        for (AssessmentComponentEntity comp : components) {
            ComponentScoreInput input = inputsByCode.get(comp.getComponentCode());
            if (input == null || input.status() == MarkResultStatus.UNMARKED) {
                if (comp.isRequiredComponent()) {
                    return new PolicyCalculationPreviewDto(
                            false, null, policy.getMaxInternalMarks(), null,
                            "Incomplete required component: " + comp.getComponentCode());
                }
                continue;
            }
            if (input.status() == MarkResultStatus.ABSENT) {
                if (policy.getAbsentHandling() == AbsentHandlingPolicy.REQUIRE_ALL_COMPONENTS
                        && comp.isRequiredComponent()) {
                    return new PolicyCalculationPreviewDto(
                            false, null, policy.getMaxInternalMarks(), null,
                            "Absent in required component: " + comp.getComponentCode());
                }
                if (policy.getAbsentHandling() == AbsentHandlingPolicy.EXCLUDE_FROM_AVERAGE) {
                    continue;
                }
                // TREAT_AS_ZERO_IN_AGGREGATE
                effectiveScores.add(BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP));
                includedComponents.add(comp);
                continue;
            }

            BigDecimal raw = input.rawMarks();
            if (raw == null || raw.compareTo(BigDecimal.ZERO) < 0 || raw.compareTo(comp.getMaxRawMarks()) > 0) {
                throw new IllegalArgumentException("Invalid marks for component " + comp.getComponentCode());
            }
            effectiveScores.add(raw);
            includedComponents.add(comp);
        }

        if (includedComponents.isEmpty()) {
            return new PolicyCalculationPreviewDto(
                    false, null, policy.getMaxInternalMarks(), null,
                    "No eligible component marks available for calculation");
        }

        BigDecimal total = switch (policy.getCalculationStrategy()) {
            case SUM_OF_COMPONENTS -> effectiveScores.stream()
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(scale, RoundingMode.HALF_UP);
            case SCALED_SUM -> computeScaledSum(includedComponents, effectiveScores, scale);
            case WEIGHTED_SUM -> computeWeightedSum(includedComponents, effectiveScores, policy.getMaxInternalMarks(), scale);
            case AVERAGE_OF_COMPONENTS -> computeAverage(includedComponents, effectiveScores, policy.getMaxInternalMarks(), scale);
            case BEST_N_AVERAGE -> computeBestNAverage(
                    includedComponents, effectiveScores, policy.getBestNCount(), policy.getMaxInternalMarks(), scale);
        };

        if (total.compareTo(policy.getMaxInternalMarks()) > 0) {
            total = policy.getMaxInternalMarks().setScale(scale, RoundingMode.HALF_UP);
        }

        Boolean meetsMin = policy.getMinimumPassMarks() != null
                ? total.compareTo(policy.getMinimumPassMarks()) >= 0
                : null;

        String explanation = String.format(
                "%s (%s) across %d component(s) = %s / %s",
                policy.getPolicyName(),
                policy.getCalculationStrategy(),
                includedComponents.size(),
                total.toPlainString(),
                policy.getMaxInternalMarks().toPlainString()
        );

        return new PolicyCalculationPreviewDto(true, total, policy.getMaxInternalMarks(), meetsMin, explanation);
    }

    private BigDecimal computeScaledSum(
            List<AssessmentComponentEntity> comps,
            List<BigDecimal> scores,
            int scale
    ) {
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 0; i < comps.size(); i++) {
            AssessmentComponentEntity c = comps.get(i);
            BigDecimal targetMax = c.getConvertedMaxMarks() != null ? c.getConvertedMaxMarks() : c.getMaxRawMarks();
            sum = sum.add(MarksCalculator.scaleMarks(scores.get(i), c.getMaxRawMarks(), targetMax, scale));
        }
        return sum.setScale(scale, RoundingMode.HALF_UP);
    }

    private BigDecimal computeWeightedSum(
            List<AssessmentComponentEntity> comps,
            List<BigDecimal> scores,
            BigDecimal maxInternal,
            int scale
    ) {
        BigDecimal hundred = BigDecimal.valueOf(100);
        BigDecimal weightedPct = BigDecimal.ZERO;
        for (int i = 0; i < comps.size(); i++) {
            AssessmentComponentEntity c = comps.get(i);
            BigDecimal weight = c.getWeightPercentage() != null ? c.getWeightPercentage() : BigDecimal.ZERO;
            BigDecimal ratio = scores.get(i).divide(c.getMaxRawMarks(), 6, RoundingMode.HALF_UP);
            weightedPct = weightedPct.add(ratio.multiply(weight));
        }
        return weightedPct.multiply(maxInternal).divide(hundred, scale, RoundingMode.HALF_UP);
    }

    private BigDecimal computeAverage(
            List<AssessmentComponentEntity> comps,
            List<BigDecimal> scores,
            BigDecimal maxInternal,
            int scale
    ) {
        BigDecimal pctSum = BigDecimal.ZERO;
        for (int i = 0; i < comps.size(); i++) {
            pctSum = pctSum.add(scores.get(i).divide(comps.get(i).getMaxRawMarks(), 6, RoundingMode.HALF_UP));
        }
        BigDecimal avgRatio = pctSum.divide(BigDecimal.valueOf(comps.size()), 6, RoundingMode.HALF_UP);
        return avgRatio.multiply(maxInternal).setScale(scale, RoundingMode.HALF_UP);
    }

    private BigDecimal computeBestNAverage(
            List<AssessmentComponentEntity> comps,
            List<BigDecimal> scores,
            Integer bestN,
            BigDecimal maxInternal,
            int scale
    ) {
        int n = bestN != null && bestN > 0 ? Math.min(bestN, comps.size()) : comps.size();
        List<BigDecimal> ratios = new ArrayList<>();
        for (int i = 0; i < comps.size(); i++) {
            ratios.add(scores.get(i).divide(comps.get(i).getMaxRawMarks(), 6, RoundingMode.HALF_UP));
        }
        ratios.sort(Comparator.reverseOrder());
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 0; i < n; i++) {
            sum = sum.add(ratios.get(i));
        }
        BigDecimal avgRatio = sum.divide(BigDecimal.valueOf(n), 6, RoundingMode.HALF_UP);
        return avgRatio.multiply(maxInternal).setScale(scale, RoundingMode.HALF_UP);
    }
}
