package com.smartcampus.examination.service;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.examination.domain.AssessmentStatus;
import com.smartcampus.examination.domain.MarkResultStatus;
import com.smartcampus.examination.dto.ExaminationDtos.AmendPublishedMarkRequest;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentDetailDto;
import com.smartcampus.examination.dto.ExaminationDtos.MarksAmendmentAuditDto;
import com.smartcampus.examination.persistence.entity.AssessmentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentMarkEntity;
import com.smartcampus.examination.persistence.entity.MarksAmendmentAuditEntity;
import com.smartcampus.examination.persistence.repository.AssessmentJpaRepository;
import com.smartcampus.examination.persistence.repository.AssessmentMarkJpaRepository;
import com.smartcampus.examination.persistence.repository.MarksAmendmentAuditJpaRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Enforces published-marks immutability by default until an institutional amendment policy is enabled.
 * When enabled, only the originally responsible active lecturer may amend with a mandatory reason and append-only audit.
 */
@Service
public class MarksAmendmentService {

    private final AssessmentMarkJpaRepository markRepository;
    private final AssessmentJpaRepository assessmentRepository;
    private final MarksAmendmentAuditJpaRepository auditRepository;
    private final AssessmentManagementService assessmentService;
    private final AuthAuditService authAuditService;
    private final Clock clock;
    private final boolean amendmentEnabled;

    public MarksAmendmentService(
            AssessmentMarkJpaRepository markRepository,
            AssessmentJpaRepository assessmentRepository,
            MarksAmendmentAuditJpaRepository auditRepository,
            AssessmentManagementService assessmentService,
            AuthAuditService authAuditService,
            Clock clock,
            @Value("${smartcampus.marks.amendment-enabled:false}") boolean amendmentEnabled
    ) {
        this.markRepository = markRepository;
        this.assessmentRepository = assessmentRepository;
        this.auditRepository = auditRepository;
        this.assessmentService = assessmentService;
        this.authAuditService = authAuditService;
        this.clock = clock;
        this.amendmentEnabled = amendmentEnabled;
    }

    @Transactional
    public AssessmentDetailDto amendPublishedMark(
            UUID assessmentId,
            AmendPublishedMarkRequest req,
            UUID teacherId,
            String actor
    ) {
        if (!amendmentEnabled) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Published marks are read-only until an institutional marks amendment policy is configured");
        }

        AssessmentMarkEntity mark = markRepository.findByIdForUpdate(req.assessmentMarkId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment mark not found"));

        AssessmentEntity assessment = mark.getAssessment();
        if (!assessment.getId().equals(assessmentId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mark does not belong to the specified assessment");
        }
        if (!assessment.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the responsible lecturer may amend marks");
        }
        if (assessment.getAssessmentStatus() != AssessmentStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only PUBLISHED assessment marks use the amendment workflow");
        }
        if (req.newStatus() == MarkResultStatus.UNMARKED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot revert a published mark to UNMARKED");
        }

        int allowedScale = assessment.getPolicy() != null ? assessment.getPolicy().getDecimalScale() : 2;
        AssessmentManagementService.validateMarkItem(req.newStatus(), req.newMarks(), assessment.getMaxMarks(), allowedScale);

        MarkResultStatus prevStatus = mark.getResultStatus();
        BigDecimal prevMarks = mark.getRawMarks();

        mark.applyAmendment(req.newStatus(), req.newMarks(), req.remarks() != null ? req.remarks().trim() : null);
        markRepository.save(mark);

        auditRepository.save(new MarksAmendmentAuditEntity(
                UUID.randomUUID(),
                assessment,
                mark,
                mark.getStudent(),
                assessment.getTeacher(),
                prevMarks,
                req.newMarks(),
                prevStatus,
                req.newStatus(),
                req.reason().trim(),
                actor,
                clock.instant(),
                UUID.randomUUID().toString().substring(0, 12)
        ));

        authAuditService.record(actor, null, "MARKS_AMENDED", "SUCCESS",
                "Amended mark " + mark.getId() + " in assessment " + assessmentId);

        AssessmentEntity reloaded = assessmentRepository.findWithContextById(assessmentId).orElse(assessment);
        return assessmentService.buildDetail(reloaded);
    }

    @Transactional(readOnly = true)
    public Page<MarksAmendmentAuditDto> listAdminAudit(int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        return auditRepository.findAllByOrderByAmendedAtDesc(pageable).map(a -> new MarksAmendmentAuditDto(
                a.getId(),
                a.getAssessment().getId(),
                a.getAssessment().getAssessmentTitle(),
                a.getAssessment().getSubject().getCode().value(),
                a.getStudent().getUsn().value(),
                a.getStudent().getFirstName() + " " + a.getStudent().getLastName(),
                a.getTeacher().getFirstName() + " " + a.getTeacher().getLastName(),
                a.getPreviousStatus(),
                a.getPreviousMarks(),
                a.getNewStatus(),
                a.getNewMarks(),
                a.getAmendmentReason(),
                a.getAmendedBy(),
                a.getAmendedAt()
        ));
    }
}
