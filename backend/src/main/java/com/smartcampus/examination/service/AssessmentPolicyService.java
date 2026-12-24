package com.smartcampus.examination.service;

import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.examination.domain.CalculationStrategy;
import com.smartcampus.examination.domain.MarkResultStatus;
import com.smartcampus.examination.domain.PolicyStatus;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentComponentDto;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentComponentRequest;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentPolicyDto;
import com.smartcampus.examination.dto.ExaminationDtos.CreateAssessmentPolicyRequest;
import com.smartcampus.examination.dto.ExaminationDtos.PolicyCalculationPreviewDto;
import com.smartcampus.examination.dto.ExaminationDtos.PolicyPreviewSampleInput;
import com.smartcampus.examination.dto.ExaminationDtos.UpdateAssessmentPolicyRequest;
import com.smartcampus.examination.persistence.entity.AssessmentComponentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentPolicyEntity;
import com.smartcampus.examination.persistence.repository.AssessmentComponentJpaRepository;
import com.smartcampus.examination.persistence.repository.AssessmentPolicyJpaRepository;
import com.smartcampus.examination.service.MarksCalculationService.ComponentScoreInput;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AssessmentPolicyService {

    private final AssessmentPolicyJpaRepository policyRepository;
    private final AssessmentComponentJpaRepository componentRepository;
    private final AcademicYearJpaRepository academicYearRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final MarksCalculationService calculationService;
    private final Clock clock;

    public AssessmentPolicyService(
            AssessmentPolicyJpaRepository policyRepository,
            AssessmentComponentJpaRepository componentRepository,
            AcademicYearJpaRepository academicYearRepository,
            DepartmentJpaRepository departmentRepository,
            MarksCalculationService calculationService,
            Clock clock
    ) {
        this.policyRepository = policyRepository;
        this.componentRepository = componentRepository;
        this.academicYearRepository = academicYearRepository;
        this.departmentRepository = departmentRepository;
        this.calculationService = calculationService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AssessmentPolicyDto> listPolicies() {
        return policyRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public AssessmentPolicyDto getPolicy(UUID id) {
        AssessmentPolicyEntity policy = policyRepository.findWithContextById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment policy not found"));
        return toDto(policy);
    }

    @Transactional
    public AssessmentPolicyDto createPolicy(CreateAssessmentPolicyRequest req, String actor) {
        AcademicYearEntity year = academicYearRepository.findById(req.academicYearId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found"));
        DepartmentEntity dept = null;
        if (req.departmentId() != null) {
            dept = departmentRepository.findById(req.departmentId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
        }

        validatePolicyRules(
                req.calculationStrategy(),
                req.bestNCount(),
                req.maxInternalMarks(),
                req.minimumPassMarks(),
                req.effectiveFrom(),
                req.effectiveTo(),
                req.components()
        );

        int nextVersion = policyRepository.findMaxVersionForContext(
                year.getId(), dept != null ? dept.getId() : null, req.subjectType()) + 1;

        AssessmentPolicyEntity policy = new AssessmentPolicyEntity(
                UUID.randomUUID(),
                req.policyName().trim(),
                req.schemeCode().trim().toUpperCase(),
                year,
                dept,
                req.subjectType(),
                nextVersion,
                req.calculationStrategy(),
                req.bestNCount(),
                req.maxInternalMarks(),
                req.minimumPassMarks(),
                req.decimalScale(),
                req.absentHandling(),
                req.effectiveFrom(),
                req.effectiveTo(),
                actor
        );
        policyRepository.save(policy);
        saveComponents(policy, req.components());
        return toDto(policy);
    }

    @Transactional
    public AssessmentPolicyDto updateDraftPolicy(UUID id, UpdateAssessmentPolicyRequest req) {
        AssessmentPolicyEntity policy = policyRepository.findWithContextById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment policy not found"));
        if (policy.getPolicyStatus() != PolicyStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only DRAFT assessment policies can be modified; create a new version instead");
        }

        validatePolicyRules(
                req.calculationStrategy(),
                req.bestNCount(),
                req.maxInternalMarks(),
                req.minimumPassMarks(),
                req.effectiveFrom(),
                req.effectiveTo(),
                req.components()
        );

        policy.updateDraft(
                req.policyName().trim(),
                req.schemeCode().trim().toUpperCase(),
                req.calculationStrategy(),
                req.bestNCount(),
                req.maxInternalMarks(),
                req.minimumPassMarks(),
                req.decimalScale(),
                req.absentHandling(),
                req.effectiveFrom(),
                req.effectiveTo()
        );
        policyRepository.save(policy);
        componentRepository.deleteByPolicyId(policy.getId());
        componentRepository.flush();
        saveComponents(policy, req.components());
        return toDto(policy);
    }

    @Transactional
    public AssessmentPolicyDto activatePolicy(UUID id, String actor) {
        AssessmentPolicyEntity policy = policyRepository.findWithContextById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment policy not found"));
        if (policy.getPolicyStatus() == PolicyStatus.ARCHIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived policies cannot be re-activated");
        }
        if (policy.getPolicyStatus() == PolicyStatus.ACTIVE) {
            return toDto(policy);
        }

        List<AssessmentComponentEntity> comps = componentRepository.findByPolicyIdOrderByDisplayOrderAsc(policy.getId());
        if (comps.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Policy must have at least one component before activation");
        }

        UUID deptId = policy.getDepartment() != null ? policy.getDepartment().getId() : null;
        Optional<AssessmentPolicyEntity> existingActive = policyRepository.findExactContextByStatus(
                policy.getAcademicYear().getId(), deptId, policy.getSubjectType(), PolicyStatus.ACTIVE);
        existingActive.ifPresent(prev -> {
            prev.archive();
            policyRepository.saveAndFlush(prev);
        });

        policy.activate(actor, clock.instant());
        policyRepository.save(policy);
        return toDto(policy);
    }

    @Transactional
    public AssessmentPolicyDto archivePolicy(UUID id) {
        AssessmentPolicyEntity policy = policyRepository.findWithContextById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment policy not found"));
        if (policy.getPolicyStatus() == PolicyStatus.ARCHIVED) {
            return toDto(policy);
        }
        policy.archive();
        policyRepository.save(policy);
        return toDto(policy);
    }

    @Transactional(readOnly = true)
    public PolicyCalculationPreviewDto previewPolicyCalculation(UUID id, List<PolicyPreviewSampleInput> inputs) {
        AssessmentPolicyEntity policy = policyRepository.findWithContextById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment policy not found"));
        List<AssessmentComponentEntity> comps = componentRepository.findByPolicyIdOrderByDisplayOrderAsc(id);

        Map<String, ComponentScoreInput> map = new HashMap<>();
        for (PolicyPreviewSampleInput in : inputs) {
            String code = in.componentCode().trim().toUpperCase();
            AssessmentComponentEntity comp = comps.stream()
                    .filter(c -> c.getComponentCode().equalsIgnoreCase(code))
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown component code: " + code));
            if (in.absent()) {
                map.put(code, new ComponentScoreInput(comp.getId(), code, MarkResultStatus.ABSENT, null));
            } else {
                if (in.rawMarks() == null || in.rawMarks().compareTo(BigDecimal.ZERO) < 0 || in.rawMarks().compareTo(comp.getMaxRawMarks()) > 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Preview marks out of range for " + code);
                }
                map.put(code, new ComponentScoreInput(comp.getId(), code, MarkResultStatus.SCORED, in.rawMarks()));
            }
        }
        return calculationService.calculateForPolicy(policy, comps, map);
    }

    @Transactional(readOnly = true)
    public Optional<AssessmentPolicyEntity> resolveActivePolicy(UUID academicYearId, UUID departmentId, SubjectType subjectType) {
        List<AssessmentPolicyEntity> candidates = policyRepository.findApplicableActivePolicies(academicYearId, departmentId, subjectType);
        return candidates.isEmpty() ? Optional.empty() : Optional.of(candidates.get(0));
    }

    private void saveComponents(AssessmentPolicyEntity policy, List<AssessmentComponentRequest> requests) {
        for (AssessmentComponentRequest r : requests) {
            componentRepository.save(new AssessmentComponentEntity(
                    UUID.randomUUID(),
                    policy,
                    r.componentCode().trim().toUpperCase(),
                    r.componentName().trim(),
                    r.componentType(),
                    r.maxRawMarks(),
                    r.weightPercentage(),
                    r.convertedMaxMarks(),
                    r.requiredComponent(),
                    r.displayOrder()
            ));
        }
    }

    private void validatePolicyRules(
            CalculationStrategy strategy,
            Integer bestNCount,
            BigDecimal maxInternal,
            BigDecimal minPass,
            LocalDate from,
            LocalDate to,
            List<AssessmentComponentRequest> components
    ) {
        if (to != null && to.isBefore(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Effective end date cannot be before start date");
        }
        if (minPass != null && (minPass.compareTo(BigDecimal.ZERO) < 0 || minPass.compareTo(maxInternal) > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minimum pass marks must be between 0 and max internal marks");
        }
        Set<String> codes = new HashSet<>();
        for (AssessmentComponentRequest c : components) {
            String code = c.componentCode().trim().toUpperCase();
            if (!codes.add(code)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate component code: " + code);
            }
        }

        if (strategy == CalculationStrategy.BEST_N_AVERAGE) {
            if (bestNCount == null || bestNCount < 1 || bestNCount > components.size()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bestNCount must be between 1 and component count");
            }
        } else if (strategy == CalculationStrategy.WEIGHTED_SUM) {
            BigDecimal totalWeight = BigDecimal.ZERO;
            for (AssessmentComponentRequest c : components) {
                if (c.weightPercentage() == null || c.weightPercentage().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each component requires positive weightPercentage for WEIGHTED_SUM");
                }
                totalWeight = totalWeight.add(c.weightPercentage());
            }
            if (totalWeight.compareTo(new BigDecimal("100")) != 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Component weights must sum to exactly 100.00%");
            }
        } else if (strategy == CalculationStrategy.SCALED_SUM) {
            BigDecimal totalConverted = BigDecimal.ZERO;
            for (AssessmentComponentRequest c : components) {
                if (c.convertedMaxMarks() == null || c.convertedMaxMarks().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each component requires positive convertedMaxMarks for SCALED_SUM");
                }
                totalConverted = totalConverted.add(c.convertedMaxMarks());
            }
            if (totalConverted.compareTo(maxInternal) != 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Converted component maxima must sum to maxInternalMarks");
            }
        } else if (strategy == CalculationStrategy.SUM_OF_COMPONENTS) {
            BigDecimal rawSum = components.stream()
                    .map(AssessmentComponentRequest::maxRawMarks)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (rawSum.compareTo(maxInternal) != 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sum of component maxRawMarks must equal maxInternalMarks for SUM_OF_COMPONENTS");
            }
        }
    }

    public AssessmentPolicyDto toDto(AssessmentPolicyEntity p) {
        List<AssessmentComponentDto> comps = componentRepository.findByPolicyIdOrderByDisplayOrderAsc(p.getId()).stream()
                .map(c -> new AssessmentComponentDto(
                        c.getId(),
                        c.getComponentCode(),
                        c.getComponentName(),
                        c.getComponentType(),
                        c.getMaxRawMarks(),
                        c.getWeightPercentage(),
                        c.getConvertedMaxMarks(),
                        c.isRequiredComponent(),
                        c.getDisplayOrder()
                ))
                .toList();
        return new AssessmentPolicyDto(
                p.getId(),
                p.getPolicyName(),
                p.getSchemeCode(),
                p.getAcademicYear().getId(),
                p.getAcademicYear().getYearLabel(),
                p.getDepartment() != null ? p.getDepartment().getId() : null,
                p.getDepartment() != null ? p.getDepartment().getCode().value() : null,
                p.getSubjectType(),
                p.getVersionNumber(),
                p.getCalculationStrategy(),
                p.getBestNCount(),
                p.getMaxInternalMarks(),
                p.getMinimumPassMarks(),
                p.getDecimalScale(),
                p.getAbsentHandling(),
                p.getEffectiveFrom(),
                p.getEffectiveTo(),
                p.getPolicyStatus(),
                p.getCreatedBy(),
                p.getActivatedBy(),
                p.getActivatedAt(),
                comps
        );
    }
}
