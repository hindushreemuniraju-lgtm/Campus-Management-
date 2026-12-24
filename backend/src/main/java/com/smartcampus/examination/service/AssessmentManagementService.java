package com.smartcampus.examination.service;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.util.MarksCalculator;
import com.smartcampus.examination.domain.AssessmentStatus;
import com.smartcampus.examination.domain.MarkResultStatus;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentDetailDto;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentSummaryDto;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentValidationResultDto;
import com.smartcampus.examination.dto.ExaminationDtos.CreateAssessmentRequest;
import com.smartcampus.examination.dto.ExaminationDtos.GradebookRowDto;
import com.smartcampus.examination.dto.ExaminationDtos.MarkEntryItem;
import com.smartcampus.examination.dto.ExaminationDtos.PublishAssessmentRequest;
import com.smartcampus.examination.dto.ExaminationDtos.SaveDraftMarksRequest;
import com.smartcampus.examination.persistence.entity.AssessmentComponentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentMarkEntity;
import com.smartcampus.examination.persistence.entity.AssessmentPolicyEntity;
import com.smartcampus.examination.persistence.repository.AssessmentComponentJpaRepository;
import com.smartcampus.examination.persistence.repository.AssessmentJpaRepository;
import com.smartcampus.examination.persistence.repository.AssessmentMarkJpaRepository;
import com.smartcampus.notification.service.AcademicNotificationEventPublisher;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AssessmentManagementService {

    private final AssessmentJpaRepository assessmentRepository;
    private final AssessmentMarkJpaRepository markRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final AssessmentComponentJpaRepository componentRepository;
    private final StudentEnrollmentJpaRepository enrollmentRepository;
    private final AssessmentPolicyService policyService;
    private final AuthAuditService authAuditService;
    private final AcademicNotificationEventPublisher eventPublisher;
    private final Clock clock;

    public AssessmentManagementService(
            AssessmentJpaRepository assessmentRepository,
            AssessmentMarkJpaRepository markRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            AssessmentComponentJpaRepository componentRepository,
            StudentEnrollmentJpaRepository enrollmentRepository,
            AssessmentPolicyService policyService,
            AuthAuditService authAuditService,
            AcademicNotificationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.assessmentRepository = assessmentRepository;
        this.markRepository = markRepository;
        this.assignmentRepository = assignmentRepository;
        this.componentRepository = componentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.policyService = policyService;
        this.authAuditService = authAuditService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<AssessmentSummaryDto> listTeacherAssessments(UUID teacherId, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        return assessmentRepository.findByTeacherIdOrderByAssessmentDateDescCreatedAtDesc(teacherId, pageable)
                .map(this::toSummary);
    }

    @Transactional
    public AssessmentDetailDto createAssessment(CreateAssessmentRequest req, UUID teacherId, String actor) {
        FacultyAssignmentEntity assignment = assignmentRepository.findById(req.facultyAssignmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Faculty assignment not found"));

        if (!assignment.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You may only create assessments for your own faculty assignments");
        }
        if (!assignment.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Faculty assignment is inactive");
        }

        AssessmentPolicyEntity policy = policyService.resolveActivePolicy(
                assignment.getAcademicYear().getId(),
                assignment.getDepartment().getId(),
                assignment.getSubject().getSubjectType()
        ).orElse(null);

        AssessmentComponentEntity component = null;
        if (req.componentId() != null) {
            if (policy == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot bind component when no active assessment policy is configured");
            }
            component = componentRepository.findById(req.componentId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment component not found"));
            if (!component.getPolicy().getId().equals(policy.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Component does not belong to the active assessment policy");
            }
            if (assessmentRepository.existsActiveForAssignmentAndComponent(assignment.getId(), component.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "An active assessment already exists for this component and section");
            }
            if (req.maxMarks().compareTo(component.getMaxRawMarks()) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Maximum marks (" + req.maxMarks() + ") cannot exceed policy component limit (" + component.getMaxRawMarks() + ")");
            }
        }

        List<StudentEnrollmentEntity> roster = enrollmentRepository.findEligibleRosterForSectionOnDate(
                assignment.getSection().getId(), req.assessmentDate());
        if (roster.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "No eligible active students are enrolled in this section on " + req.assessmentDate());
        }

        AssessmentEntity assessment = new AssessmentEntity(
                UUID.randomUUID(),
                assignment,
                assignment.getTeacher(),
                assignment.getSubject(),
                assignment.getAcademicYear(),
                assignment.getDepartment(),
                assignment.getSection().getSemester(),
                assignment.getSection(),
                policy,
                component,
                req.assessmentTitle().trim(),
                req.assessmentDate(),
                req.maxMarks(),
                req.description() != null ? req.description().trim() : null,
                actor
        );
        assessmentRepository.save(assessment);

        List<AssessmentMarkEntity> rows = new ArrayList<>();
        for (StudentEnrollmentEntity se : roster) {
            rows.add(new AssessmentMarkEntity(UUID.randomUUID(), assessment, se.getStudent(), se));
        }
        markRepository.saveAll(rows);

        AssessmentEntity loaded = assessmentRepository.findWithContextById(assessment.getId()).orElse(assessment);
        return buildDetail(loaded);
    }

    @Transactional(readOnly = true)
    public AssessmentDetailDto getTeacherAssessmentDetail(UUID assessmentId, UUID teacherId) {
        AssessmentEntity assessment = assessmentRepository.findWithContextById(assessmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment not found"));
        if (!assessment.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assessment belongs to another lecturer");
        }
        return buildDetail(assessment);
    }

    @Transactional
    public AssessmentDetailDto saveDraftMarks(UUID assessmentId, SaveDraftMarksRequest req, UUID teacherId) {
        AssessmentEntity assessment = assessmentRepository.findByIdForUpdate(assessmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment not found"));
        if (!assessment.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assessment belongs to another lecturer");
        }
        if (assessment.getAssessmentStatus() != AssessmentStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only DRAFT assessments can be edited");
        }
        if (!Long.valueOf(assessment.getVersion()).equals(req.version())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assessment was modified concurrently; refresh before saving");
        }

        List<AssessmentMarkEntity> existingRows = markRepository.findByAssessmentIdOrderByStudentUsnAsc(assessmentId);
        Map<UUID, AssessmentMarkEntity> byStudentId = new HashMap<>();
        for (AssessmentMarkEntity row : existingRows) {
            byStudentId.put(row.getStudent().getId(), row);
        }

        int allowedScale = assessment.getPolicy() != null ? assessment.getPolicy().getDecimalScale() : 2;
        Set<UUID> seen = new HashSet<>();
        for (MarkEntryItem item : req.marks()) {
            if (!seen.add(item.studentId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate studentId in marks payload: " + item.studentId());
            }
            AssessmentMarkEntity row = byStudentId.get(item.studentId());
            if (row == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student is not in this assessment's eligible roster");
            }
            validateMarkItem(item.resultStatus(), item.rawMarks(), assessment.getMaxMarks(), allowedScale);
            row.updateDraft(item.resultStatus(), item.rawMarks(), item.remarks() != null ? item.remarks().trim() : null);
        }

        markRepository.saveAll(existingRows);
        AssessmentEntity reloaded = assessmentRepository.findWithContextById(assessmentId).orElse(assessment);
        return buildDetail(reloaded);
    }

    @Transactional(readOnly = true)
    public AssessmentValidationResultDto validateAssessmentForPublication(UUID assessmentId, UUID teacherId) {
        AssessmentEntity assessment = assessmentRepository.findWithContextById(assessmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment not found"));
        if (!assessment.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assessment belongs to another lecturer");
        }
        List<AssessmentMarkEntity> rows = markRepository.findByAssessmentIdOrderByStudentUsnAsc(assessmentId);
        List<String> errors = new ArrayList<>();
        if (assessment.getAssessmentStatus() != AssessmentStatus.DRAFT) {
            errors.add("Assessment is already " + assessment.getAssessmentStatus());
        }
        if (rows.isEmpty()) {
            errors.add("Assessment has no eligible students");
        }

        long scored = 0;
        long absent = 0;
        long unmarked = 0;
        for (AssessmentMarkEntity r : rows) {
            if (r.getResultStatus() == MarkResultStatus.SCORED) scored++;
            else if (r.getResultStatus() == MarkResultStatus.ABSENT) absent++;
            else unmarked++;
        }
        if (unmarked > 0) {
            errors.add(unmarked + " student(s) remain UNMARKED");
        }
        return new AssessmentValidationResultDto(errors.isEmpty(), rows.size(), scored, absent, unmarked, errors);
    }

    @Transactional
    public AssessmentDetailDto publishAssessment(UUID assessmentId, PublishAssessmentRequest req, UUID teacherId, String actor) {
        AssessmentEntity assessment = assessmentRepository.findByIdForUpdate(assessmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment not found"));
        if (!assessment.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assessment belongs to another lecturer");
        }
        if (assessment.getAssessmentStatus() != AssessmentStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assessment has already been published or archived");
        }
        if (!Long.valueOf(assessment.getVersion()).equals(req.version())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assessment version mismatch; refresh before publishing");
        }

        List<AssessmentMarkEntity> rows = markRepository.findByAssessmentIdOrderByStudentUsnAsc(assessmentId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Cannot publish an empty gradebook");
        }
        int allowedScale = assessment.getPolicy() != null ? assessment.getPolicy().getDecimalScale() : 2;
        for (AssessmentMarkEntity r : rows) {
            if (r.getResultStatus() == MarkResultStatus.UNMARKED) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "All students must be SCORED or ABSENT before publication");
            }
            validateMarkItem(r.getResultStatus(), r.getRawMarks(), assessment.getMaxMarks(), allowedScale);
            r.snapshotPublished();
        }
        markRepository.saveAll(rows);
        markRepository.flush();

        assessment.publish(actor, clock.instant());
        assessmentRepository.save(assessment);
        eventPublisher.publishMarksPublished(assessment, rows);
        authAuditService.record(actor, null, "ASSESSMENT_PUBLISHED", "SUCCESS", "Assessment " + assessment.getId() + " published");

        AssessmentEntity reloaded = assessmentRepository.findWithContextById(assessmentId).orElse(assessment);
        return buildDetail(reloaded);
    }

    public static void validateMarkItem(
            MarkResultStatus status,
            BigDecimal rawMarks,
            BigDecimal maxMarks,
            int allowedScale
    ) {
        if (status == MarkResultStatus.SCORED) {
            if (rawMarks == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Marks are required when status is SCORED");
            }
            if (rawMarks.compareTo(BigDecimal.ZERO) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Marks cannot be negative");
            }
            if (rawMarks.compareTo(maxMarks) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Marks (" + rawMarks + ") cannot exceed maximum (" + maxMarks + ")");
            }
            if (Math.max(0, rawMarks.stripTrailingZeros().scale()) > allowedScale) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Marks decimal precision exceeds policy limit of " + allowedScale + " decimal place(s)");
            }
        } else {
            if (rawMarks != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Raw marks must be empty when status is " + status);
            }
        }
    }

    public AssessmentSummaryDto toSummary(AssessmentEntity a) {
        List<AssessmentMarkEntity> rows = markRepository.findByAssessmentIdOrderByStudentUsnAsc(a.getId());
        long scored = 0;
        long absent = 0;
        long unmarked = 0;
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal highest = null;
        BigDecimal lowest = null;
        for (AssessmentMarkEntity r : rows) {
            if (r.getResultStatus() == MarkResultStatus.SCORED && r.getRawMarks() != null) {
                scored++;
                sum = sum.add(r.getRawMarks());
                if (highest == null || r.getRawMarks().compareTo(highest) > 0) highest = r.getRawMarks();
                if (lowest == null || r.getRawMarks().compareTo(lowest) < 0) lowest = r.getRawMarks();
            } else if (r.getResultStatus() == MarkResultStatus.ABSENT) {
                absent++;
            } else {
                unmarked++;
            }
        }
        BigDecimal avg = scored > 0 ? sum.divide(BigDecimal.valueOf(scored), 2, RoundingMode.HALF_UP) : null;
        return new AssessmentSummaryDto(
                a.getId(),
                a.getFacultyAssignment().getId(),
                a.getSubject().getCode().value(),
                a.getSubject().getName(),
                a.getSubject().getSubjectType(),
                a.getAcademicYear().getYearLabel(),
                a.getDepartment().getCode().value(),
                a.getSemester().getSemesterNumber(),
                a.getSection().getSectionName(),
                a.getTeacher().getFirstName() + " " + a.getTeacher().getLastName(),
                a.getTeacher().getFacultyId().value(),
                a.getPolicy() != null ? a.getPolicy().getId() : null,
                a.getPolicy() != null ? a.getPolicy().getPolicyName() : null,
                a.getComponent() != null ? a.getComponent().getComponentCode() : null,
                a.getComponent() != null ? a.getComponent().getComponentName() : null,
                a.getAssessmentTitle(),
                a.getAssessmentDate(),
                a.getMaxMarks(),
                a.getDescription(),
                a.getAssessmentStatus(),
                a.getVersion(),
                rows.size(),
                scored,
                absent,
                unmarked,
                avg,
                highest,
                lowest,
                a.getPublishedAt(),
                a.getPublishedBy()
        );
    }

    public AssessmentDetailDto buildDetail(AssessmentEntity a) {
        List<GradebookRowDto> roster = markRepository.findByAssessmentIdOrderByStudentUsnAsc(a.getId()).stream()
                .map(r -> {
                    BigDecimal pct = r.getResultStatus() == MarkResultStatus.SCORED
                            ? MarksCalculator.calculatePercentage(r.getRawMarks(), a.getMaxMarks(), false)
                            : (r.getResultStatus() == MarkResultStatus.ABSENT ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : null);
                    return new GradebookRowDto(
                            r.getId(),
                            r.getStudent().getId(),
                            r.getStudent().getUsn().value(),
                            r.getStudent().getFirstName() + " " + r.getStudent().getLastName(),
                            r.getResultStatus(),
                            r.getRawMarks(),
                            pct,
                            r.getOriginalPublishedStatus(),
                            r.getOriginalPublishedMarks(),
                            r.getRemarks(),
                            r.getVersion()
                    );
                })
                .toList();
        return new AssessmentDetailDto(toSummary(a), roster);
    }
}
