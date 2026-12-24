package com.smartcampus.examination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartcampus.common.domain.AcademicPeriod;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.persistence.entity.AcademicPeriodEmbeddable;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.util.MarksCalculator;
import com.smartcampus.examination.domain.AbsentHandlingPolicy;
import com.smartcampus.examination.domain.CalculationStrategy;
import com.smartcampus.examination.domain.ComponentType;
import com.smartcampus.examination.domain.MarkResultStatus;
import com.smartcampus.examination.dto.ExaminationDtos.PolicyCalculationPreviewDto;
import com.smartcampus.examination.persistence.entity.AssessmentComponentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentPolicyEntity;
import com.smartcampus.examination.service.MarksCalculationService;
import com.smartcampus.examination.service.MarksCalculationService.ComponentScoreInput;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MarksCalculationUnitTest {

    private final MarksCalculationService service = new MarksCalculationService();

    private AssessmentPolicyEntity policy(CalculationStrategy strategy, Integer bestN, BigDecimal maxInternal, AbsentHandlingPolicy absent) {
        AcademicYearEntity year = new AcademicYearEntity(
                UUID.randomUUID(), "2026-27",
                new AcademicPeriodEmbeddable(new AcademicPeriod(LocalDate.of(2026, 8, 1), LocalDate.of(2027, 6, 30))),
                true);
        return new AssessmentPolicyEntity(
                UUID.randomUUID(), "Illustrative Policy", "VTU_2025_EX", year, null,
                SubjectType.THEORY, 1, strategy, bestN, maxInternal, new BigDecimal("20.00"), 2,
                absent, LocalDate.of(2026, 8, 1), null, "ADMIN01");
    }

    @Test
    void handlesMissingPolicyAndIncompleteRequiredComponentsHonestly() {
        PolicyCalculationPreviewDto missing = service.calculateForPolicy(null, List.of(), Map.of());
        assertThat(missing.policyComplete()).isFalse();
        assertThat(missing.calculatedInternalMarks()).isNull();
        assertThat(missing.explanation()).contains("Assessment Policy Not Configured");

        AssessmentPolicyEntity p = policy(CalculationStrategy.AVERAGE_OF_COMPONENTS, null, new BigDecimal("50.00"), AbsentHandlingPolicy.REQUIRE_ALL_COMPONENTS);
        AssessmentComponentEntity c1 = new AssessmentComponentEntity(UUID.randomUUID(), p, "IA1", "IA 1", ComponentType.INTERNAL_TEST, new BigDecimal("30"), null, null, true, 1);
        AssessmentComponentEntity c2 = new AssessmentComponentEntity(UUID.randomUUID(), p, "IA2", "IA 2", ComponentType.INTERNAL_TEST, new BigDecimal("30"), null, null, true, 2);

        PolicyCalculationPreviewDto incomplete = service.calculateForPolicy(
                p, List.of(c1, c2), Map.of("IA1", new ComponentScoreInput(c1.getId(), "IA1", MarkResultStatus.SCORED, new BigDecimal("24"))));
        assertThat(incomplete.policyComplete()).isFalse();
        assertThat(incomplete.calculatedInternalMarks()).isNull();
    }

    @Test
    void calculatesWeightedBestNAndScaledStrategiesWithBigDecimal() {
        AssessmentPolicyEntity weighted = policy(CalculationStrategy.WEIGHTED_SUM, null, new BigDecimal("50.00"), AbsentHandlingPolicy.TREAT_AS_ZERO_IN_AGGREGATE);
        AssessmentComponentEntity ia = new AssessmentComponentEntity(UUID.randomUUID(), weighted, "IA1", "IA 1", ComponentType.INTERNAL_TEST, new BigDecimal("30"), new BigDecimal("60"), null, true, 1);
        AssessmentComponentEntity asg = new AssessmentComponentEntity(UUID.randomUUID(), weighted, "ASG", "Assignment", ComponentType.ASSIGNMENT, new BigDecimal("20"), new BigDecimal("40"), null, true, 2);

        // IA: 24/30 (80% * 60 = 48%), ASG: 15/20 (75% * 40 = 30%) => 78% of 50 = 39.00
        PolicyCalculationPreviewDto wRes = service.calculateForPolicy(weighted, List.of(ia, asg), Map.of(
                "IA1", new ComponentScoreInput(ia.getId(), "IA1", MarkResultStatus.SCORED, new BigDecimal("24")),
                "ASG", new ComponentScoreInput(asg.getId(), "ASG", MarkResultStatus.SCORED, new BigDecimal("15"))
        ));
        assertThat(wRes.policyComplete()).isTrue();
        assertThat(wRes.calculatedInternalMarks()).isEqualByComparingTo("39.00");
        assertThat(wRes.meetsMinimumPassMarks()).isTrue();

        // Best-N (best 2 of 3)
        AssessmentPolicyEntity bestN = policy(CalculationStrategy.BEST_N_AVERAGE, 2, new BigDecimal("30.00"), AbsentHandlingPolicy.TREAT_AS_ZERO_IN_AGGREGATE);
        AssessmentComponentEntity t1 = new AssessmentComponentEntity(UUID.randomUUID(), bestN, "IA1", "IA 1", ComponentType.INTERNAL_TEST, new BigDecimal("30"), null, null, true, 1);
        AssessmentComponentEntity t2 = new AssessmentComponentEntity(UUID.randomUUID(), bestN, "IA2", "IA 2", ComponentType.INTERNAL_TEST, new BigDecimal("30"), null, null, true, 2);
        AssessmentComponentEntity t3 = new AssessmentComponentEntity(UUID.randomUUID(), bestN, "IA3", "IA 3", ComponentType.INTERNAL_TEST, new BigDecimal("30"), null, null, true, 3);
        PolicyCalculationPreviewDto bRes = service.calculateForPolicy(bestN, List.of(t1, t2, t3), Map.of(
                "IA1", new ComponentScoreInput(t1.getId(), "IA1", MarkResultStatus.SCORED, new BigDecimal("10")),
                "IA2", new ComponentScoreInput(t2.getId(), "IA2", MarkResultStatus.SCORED, new BigDecimal("24")),
                "IA3", new ComponentScoreInput(t3.getId(), "IA3", MarkResultStatus.SCORED, new BigDecimal("28"))
        ));
        assertThat(bRes.calculatedInternalMarks()).isEqualByComparingTo("26.00");

        // Scale helper
        assertThat(MarksCalculator.scaleMarks(new BigDecimal("24"), new BigDecimal("30"), new BigDecimal("20"), 2))
                .isEqualByComparingTo("16.00");
        assertThatThrownBy(() -> MarksCalculator.scaleMarks(new BigDecimal("31"), new BigDecimal("30"), new BigDecimal("20"), 2))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
