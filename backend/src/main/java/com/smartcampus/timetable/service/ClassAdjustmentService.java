package com.smartcampus.timetable.service;

import com.smartcampus.attendance.persistence.repository.AttendanceSessionJpaRepository;
import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.notification.service.AcademicNotificationEventPublisher;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.domain.AdjustmentApprovalMode;
import com.smartcampus.timetable.domain.AdjustmentStatus;
import com.smartcampus.timetable.domain.AdjustmentType;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.TimetableStatus;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.AdjustmentPolicyDto;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.AdminAdjustmentDashboardDto;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.ClassAdjustmentDto;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.CreateAdjustmentRequest;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.TeacherOptionDto;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.UpdateAdjustmentPolicyRequest;
import com.smartcampus.timetable.persistence.entity.ClassAdjustmentPolicyEntity;
import com.smartcampus.timetable.persistence.entity.ClassAdjustmentRequestEntity;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableDateOverrideEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import com.smartcampus.timetable.persistence.repository.AcademicHolidayJpaRepository;
import com.smartcampus.timetable.persistence.repository.ClassAdjustmentPolicyJpaRepository;
import com.smartcampus.timetable.persistence.repository.ClassAdjustmentRequestJpaRepository;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableDateOverrideJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Manages faculty class swapping, temporary substitution, subject replacement,
 * rescheduling, and lab exchanges using non-destructive date-specific overrides.
 */
@Service
public class ClassAdjustmentService {

    private static final UUID DEFAULT_POLICY_ID = UUID.fromString("00000000-0000-0000-0000-000000000651");

    private final ClassAdjustmentRequestJpaRepository requestRepository;
    private final TimetableDateOverrideJpaRepository overrideRepository;
    private final ClassAdjustmentPolicyJpaRepository policyRepository;
    private final AcademicHolidayJpaRepository holidayRepository;
    private final TimetableEntryJpaRepository entryRepository;
    private final TeacherJpaRepository teacherRepository;
    private final SubjectJpaRepository subjectRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final PeriodConfigurationJpaRepository periodRepository;
    private final ClassroomJpaRepository classroomRepository;
    private final AttendanceSessionJpaRepository attendanceSessionRepository;
    private final AcademicNotificationEventPublisher notificationPublisher;
    private final AuthAuditService auditService;
    private final Clock clock;
    private final ZoneId campusZone;

    public ClassAdjustmentService(
            ClassAdjustmentRequestJpaRepository requestRepository,
            TimetableDateOverrideJpaRepository overrideRepository,
            ClassAdjustmentPolicyJpaRepository policyRepository,
            AcademicHolidayJpaRepository holidayRepository,
            TimetableEntryJpaRepository entryRepository,
            TeacherJpaRepository teacherRepository,
            SubjectJpaRepository subjectRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            PeriodConfigurationJpaRepository periodRepository,
            ClassroomJpaRepository classroomRepository,
            AttendanceSessionJpaRepository attendanceSessionRepository,
            AcademicNotificationEventPublisher notificationPublisher,
            AuthAuditService auditService,
            Clock clock,
            @Value("${smartcampus.campus.timezone:Asia/Kolkata}") String timezone
    ) {
        this.requestRepository = requestRepository;
        this.overrideRepository = overrideRepository;
        this.policyRepository = policyRepository;
        this.holidayRepository = holidayRepository;
        this.entryRepository = entryRepository;
        this.teacherRepository = teacherRepository;
        this.subjectRepository = subjectRepository;
        this.assignmentRepository = assignmentRepository;
        this.periodRepository = periodRepository;
        this.classroomRepository = classroomRepository;
        this.attendanceSessionRepository = attendanceSessionRepository;
        this.notificationPublisher = notificationPublisher;
        this.auditService = auditService;
        this.clock = clock;
        this.campusZone = ZoneId.of(timezone);
    }

    @Transactional
    public ClassAdjustmentDto createFacultyRequest(CreateAdjustmentRequest req, UUID teacherId, String identifier) {
        return createInternal(req, teacherId, false, identifier);
    }

    @Transactional
    public ClassAdjustmentDto createAdminDirectedRequest(CreateAdjustmentRequest req, String adminIdentifier) {
        TimetableEntryEntity source = entryRepository.findById(req.sourceEntryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Source timetable entry not found"));
        if (source.getFacultyAssignment() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Activities without an assigned faculty member cannot be swapped or substituted.");
        }
        return createInternal(req, source.getFacultyAssignment().getTeacher().getId(), true, adminIdentifier);
    }

    private ClassAdjustmentDto createInternal(
            CreateAdjustmentRequest req,
            UUID requestingTeacherId,
            boolean adminDirected,
            String actorIdentifier
    ) {
        TeacherEntity requestingTeacher = teacherRepository.findById(requestingTeacherId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Requesting lecturer not found"));
        TeacherEntity receivingTeacher = teacherRepository.findById(req.receivingTeacherId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Receiving lecturer not found"));
        if (receivingTeacher.getTeacherStatus() != TeacherStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Covering/receiving lecturer must be ACTIVE");
        }

        TimetableEntryEntity sourceEntry = entryRepository.findById(req.sourceEntryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Source timetable entry not found"));
        if (sourceEntry.getFacultyAssignment() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Activities without an assigned faculty member cannot be swapped or substituted.");
        }
        if (!sourceEntry.getFacultyAssignment().getTeacher().getId().equals(requestingTeacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only adjust your own scheduled class sessions");
        }

        TimetableEntryEntity targetEntry = req.targetEntryId() != null
                ? entryRepository.findById(req.targetEntryId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target timetable entry not found"))
                : null;
        PeriodConfigurationEntity proposedPeriod = req.proposedPeriodId() != null
                ? periodRepository.findById(req.proposedPeriodId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposed period not found"))
                : null;
        SubjectEntity proposedSubject = req.proposedSubjectId() != null
                ? subjectRepository.findById(req.proposedSubjectId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposed subject not found"))
                : null;
        ClassroomEntity proposedClassroom = req.proposedClassroomId() != null
                ? classroomRepository.findById(req.proposedClassroomId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposed classroom not found"))
                : null;

        ClassAdjustmentPolicyEntity policy = getOrCreatePolicy();
        String conflict = validateBusinessRules(
                req.adjustmentType(), sourceEntry, req.sourceDate(), targetEntry, req.targetDate(),
                requestingTeacher, receivingTeacher, proposedPeriod, proposedSubject, proposedClassroom,
                req.spanPeriods() != null ? req.spanPeriods() : 1, policy, null
        );
        if (conflict != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflict);
        }

        if (requestRepository.existsPendingForEntryAndDate(sourceEntry.getId(), req.sourceDate())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A pending adjustment request already exists for this session and date");
        }

        Instant now = clock.instant();
        Instant expiresAt = computeExpiry(req.sourceDate(), sourceEntry.getStartTime(), policy.getExpiryHoursBeforeClass());
        if (!expiresAt.isAfter(now)) {
            expiresAt = now.plusSeconds(3600);
        }

        ClassAdjustmentRequestEntity entity = requestRepository.save(new ClassAdjustmentRequestEntity(
                UUID.randomUUID(),
                req.adjustmentType(),
                AdjustmentStatus.PENDING,
                policy.getApprovalMode(),
                requestingTeacher,
                receivingTeacher,
                sourceEntry,
                req.sourceDate(),
                targetEntry,
                req.targetDate() != null ? req.targetDate() : req.sourceDate(),
                proposedPeriod,
                proposedSubject,
                proposedClassroom,
                req.spanPeriods() != null ? req.spanPeriods() : 1,
                req.reason().trim(),
                !adminDirected,
                false,
                adminDirected,
                expiresAt,
                actorIdentifier,
                now
        ));

        notificationPublisher.publishClassAdjustmentRequested(entity);
        auditService.record(actorIdentifier, entity.getId(), "CLASS_ADJUSTMENT_REQUESTED", "SUCCESS",
                req.adjustmentType() + " on " + req.sourceDate());
        return toDto(entity);
    }

    @Transactional
    public ClassAdjustmentDto acceptRequest(UUID requestId, UUID actorTeacherId, String identifier, String note) {
        ClassAdjustmentRequestEntity req = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Adjustment request not found"));
        if (!req.getReceivingTeacher().getId().equals(actorTeacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the designated receiving lecturer can accept this request");
        }
        if (req.getRequestStatus() != AdjustmentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Request is already in state: " + req.getRequestStatus());
        }

        Instant now = clock.instant();
        if (now.isAfter(req.getExpiresAt())) {
            req.setRequestStatus(AdjustmentStatus.EXPIRED);
            req.setUpdatedAt(now);
            requestRepository.save(req);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This adjustment request has expired");
        }

        ClassAdjustmentPolicyEntity policy = getOrCreatePolicy();
        String conflict = validateBusinessRules(
                req.getAdjustmentType(), req.getSourceEntry(), req.getSourceDate(),
                req.getTargetEntry(), req.getTargetDate(), req.getRequestingTeacher(),
                req.getReceivingTeacher(), req.getProposedPeriod(), req.getProposedSubject(),
                req.getProposedClassroom(), req.getSpanPeriods(), policy, req.getId()
        );
        if (conflict != null) {
            req.setRequestStatus(AdjustmentStatus.CONFLICTED);
            req.setConflictReason(conflict);
            req.setUpdatedAt(now);
            requestRepository.save(req);
            auditService.record(identifier, req.getId(), "CLASS_ADJUSTMENT_CONFLICTED", "FAILED", conflict);
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflict);
        }

        req.setReceivingConsented(true);
        req.setDecisionNote(note);
        req.setUpdatedAt(now);

        if (req.getApprovalMode() == AdjustmentApprovalMode.MUTUAL_PLUS_ADMIN && !req.isAdminApproved()) {
            requestRepository.save(req);
            auditService.record(identifier, req.getId(), "CLASS_ADJUSTMENT_FACULTY_CONSENTED", "SUCCESS", "Awaiting admin approval");
            return toDto(req);
        }

        finalizeAcceptance(req, now, identifier);
        return toDto(req);
    }

    @Transactional
    public ClassAdjustmentDto adminApproveRequest(UUID requestId, String adminIdentifier, String note) {
        ClassAdjustmentRequestEntity req = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Adjustment request not found"));
        if (req.getRequestStatus() != AdjustmentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only PENDING requests can be approved");
        }
        if (!req.isReceivingConsented()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Covering/receiving lecturer must consent before admin finalization");
        }
        Instant now = clock.instant();
        ClassAdjustmentPolicyEntity policy = getOrCreatePolicy();
        String conflict = validateBusinessRules(
                req.getAdjustmentType(), req.getSourceEntry(), req.getSourceDate(),
                req.getTargetEntry(), req.getTargetDate(), req.getRequestingTeacher(),
                req.getReceivingTeacher(), req.getProposedPeriod(), req.getProposedSubject(),
                req.getProposedClassroom(), req.getSpanPeriods(), policy, req.getId()
        );
        if (conflict != null) {
            req.setRequestStatus(AdjustmentStatus.CONFLICTED);
            req.setConflictReason(conflict);
            req.setUpdatedAt(now);
            requestRepository.save(req);
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflict);
        }
        req.setAdminApproved(true);
        req.setAdminReviewedBy(adminIdentifier);
        req.setAdminReviewedAt(now);
        req.setDecisionNote(note);
        finalizeAcceptance(req, now, adminIdentifier);
        return toDto(req);
    }

    private void finalizeAcceptance(ClassAdjustmentRequestEntity req, Instant now, String actorIdentifier) {
        req.setRequestStatus(AdjustmentStatus.ACCEPTED);
        req.setUpdatedAt(now);
        requestRepository.save(req);

        TimetableEntryEntity src = req.getSourceEntry();
        SubjectEntity effSubject = req.getProposedSubject() != null ? req.getProposedSubject() : src.getSubject();
        FacultyAssignmentEntity effAssignment = findMatchingAssignment(
                req.getReceivingTeacher().getId(), effSubject.getId(), src.getTimetableVersion().getSection().getId(),
                src.getFacultyAssignment());

        if (req.getAdjustmentType() == AdjustmentType.PERIOD_EXCHANGE || req.getAdjustmentType() == AdjustmentType.LAB_EXCHANGE) {
            TimetableEntryEntity tgt = req.getTargetEntry();
            LocalDate tgtDate = req.getTargetDate() != null ? req.getTargetDate() : req.getSourceDate();
            String ovType = req.getAdjustmentType() == AdjustmentType.LAB_EXCHANGE ? "LAB_EXCHANGED" : "EXCHANGED";

            // Source slot gets target's teacher/subject
            overrideRepository.save(new TimetableDateOverrideEntity(
                    UUID.randomUUID(), req, src, req.getSourceDate(), ovType,
                    tgt.getFacultyAssignment().getTeacher(), tgt.getSubject(), tgt.getFacultyAssignment(),
                    src.getPeriod(), src.getClassroom(), src.getStartTime(), src.getEndTime(), now
            ));
            // Target slot gets source's teacher/subject
            overrideRepository.save(new TimetableDateOverrideEntity(
                    UUID.randomUUID(), req, tgt, tgtDate, ovType,
                    src.getFacultyAssignment().getTeacher(), src.getSubject(), src.getFacultyAssignment(),
                    tgt.getPeriod(), tgt.getClassroom(), tgt.getStartTime(), tgt.getEndTime(), now
            ));
        } else {
            PeriodConfigurationEntity effPeriod = req.getProposedPeriod() != null ? req.getProposedPeriod() : src.getPeriod();
            ClassroomEntity effRoom = req.getProposedClassroom() != null ? req.getProposedClassroom() : src.getClassroom();
            String ovType = switch (req.getAdjustmentType()) {
                case TEMPORARY_SUBSTITUTE -> "SUBSTITUTED";
                case SUBJECT_REPLACEMENT -> "SUBJECT_REPLACED";
                case RESCHEDULE -> "RESCHEDULED";
                default -> "ADJUSTED";
            };
            overrideRepository.save(new TimetableDateOverrideEntity(
                    UUID.randomUUID(), req, src, req.getSourceDate(), ovType,
                    req.getReceivingTeacher(), effSubject, effAssignment,
                    effPeriod, effRoom, effPeriod.getStartTime(), effPeriod.getEndTime(), now
            ));
        }

        notificationPublisher.publishClassAdjustmentAccepted(req);
        auditService.record(actorIdentifier, req.getId(), "CLASS_ADJUSTMENT_ACCEPTED", "SUCCESS",
                req.getAdjustmentType() + " on " + req.getSourceDate());
    }

    @Transactional
    public ClassAdjustmentDto rejectRequest(UUID requestId, UUID actorTeacherId, String identifier, String note) {
        ClassAdjustmentRequestEntity req = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Adjustment request not found"));
        if (!req.getReceivingTeacher().getId().equals(actorTeacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the receiving lecturer can reject this request");
        }
        if (req.getRequestStatus() != AdjustmentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only PENDING requests can be rejected");
        }
        req.setRequestStatus(AdjustmentStatus.REJECTED);
        req.setDecisionNote(note);
        req.setUpdatedAt(clock.instant());
        requestRepository.save(req);
        notificationPublisher.publishClassAdjustmentRejected(req);
        auditService.record(identifier, req.getId(), "CLASS_ADJUSTMENT_REJECTED", "SUCCESS", note != null ? note : "Rejected");
        return toDto(req);
    }

    @Transactional
    public ClassAdjustmentDto withdrawRequest(UUID requestId, UUID actorTeacherId, String identifier) {
        ClassAdjustmentRequestEntity req = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Adjustment request not found"));
        if (!req.getRequestingTeacher().getId().equals(actorTeacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the requesting lecturer can withdraw this request");
        }
        if (req.getRequestStatus() != AdjustmentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only PENDING requests can be withdrawn");
        }
        req.setRequestStatus(AdjustmentStatus.CANCELLED);
        req.setUpdatedAt(clock.instant());
        requestRepository.save(req);
        notificationPublisher.publishClassAdjustmentCancelled(req);
        auditService.record(identifier, req.getId(), "CLASS_ADJUSTMENT_WITHDRAWN", "SUCCESS", "Cancelled by requester");
        return toDto(req);
    }

    @Scheduled(fixedDelay = 300000)
    @Transactional
    public void expirePendingRequests() {
        Instant now = clock.instant();
        List<ClassAdjustmentRequestEntity> expired = requestRepository.findByRequestStatusAndExpiresAtBefore(AdjustmentStatus.PENDING, now);
        for (ClassAdjustmentRequestEntity req : expired) {
            req.setRequestStatus(AdjustmentStatus.EXPIRED);
            req.setUpdatedAt(now);
            requestRepository.save(req);
        }
    }

    @Transactional(readOnly = true)
    public List<ClassAdjustmentDto> listIncoming(UUID teacherId) {
        return requestRepository.findByReceivingTeacherIdOrderByCreatedAtDesc(teacherId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<ClassAdjustmentDto> listOutgoing(UUID teacherId) {
        return requestRepository.findByRequestingTeacherIdOrderByCreatedAtDesc(teacherId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<TeacherOptionDto> listActiveTeachers() {
        return teacherRepository.findAll().stream()
                .filter(t -> t.getTeacherStatus() == TeacherStatus.ACTIVE)
                .map(t -> new TeacherOptionDto(t.getId(), t.getFacultyId().value(),
                        t.getFirstName() + " " + t.getLastName(), t.getDepartment().getCode().value()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ClassAdjustmentDto> listAdminRequests(AdjustmentStatus status, int page, int size) {
        return requestRepository.findFiltered(status, PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100)))
                .map(this::toDto);
    }

    @Transactional(readOnly = true)
    public AdminAdjustmentDashboardDto getAdminDashboard() {
        List<ClassAdjustmentRequestEntity> all = requestRepository.findAll();
        long pending = all.stream().filter(r -> r.getRequestStatus() == AdjustmentStatus.PENDING).count();
        long accepted = all.stream().filter(r -> r.getRequestStatus() == AdjustmentStatus.ACCEPTED).count();
        long rejected = all.stream().filter(r -> r.getRequestStatus() == AdjustmentStatus.REJECTED).count();
        long conflicted = all.stream().filter(r -> r.getRequestStatus() == AdjustmentStatus.CONFLICTED).count();
        ClassAdjustmentPolicyEntity p = getOrCreatePolicy();
        return new AdminAdjustmentDashboardDto(pending, accepted, rejected, conflicted, toPolicyDto(p));
    }

    @Transactional
    public AdjustmentPolicyDto updatePolicy(UpdateAdjustmentPolicyRequest req, String adminIdentifier) {
        ClassAdjustmentPolicyEntity p = getOrCreatePolicy();
        p.setApprovalMode(req.approvalMode());
        p.setAllowCrossSectionExchange(req.allowCrossSectionExchange());
        p.setExpiryHoursBeforeClass(Math.max(0, Math.min(req.expiryHoursBeforeClass(), 48)));
        p.setUpdatedBy(adminIdentifier);
        p.setUpdatedAt(clock.instant());
        policyRepository.save(p);
        auditService.record(adminIdentifier, p.getId(), "CLASS_ADJUSTMENT_POLICY_UPDATED", "SUCCESS", req.approvalMode().name());
        return toPolicyDto(p);
    }

    private String validateBusinessRules(
            AdjustmentType type,
            TimetableEntryEntity source,
            LocalDate sourceDate,
            TimetableEntryEntity target,
            LocalDate targetDate,
            TeacherEntity requestingTeacher,
            TeacherEntity receivingTeacher,
            PeriodConfigurationEntity proposedPeriod,
            SubjectEntity proposedSubject,
            ClassroomEntity proposedClassroom,
            int spanPeriods,
            ClassAdjustmentPolicyEntity policy,
            UUID ignoreRequestId
    ) {
        TimetableVersionEntity srcTv = source.getTimetableVersion();
        if (srcTv.getStatus() != TimetableStatus.PUBLISHED) {
            return "Source timetable version must be PUBLISHED.";
        }
        if (sourceDate.isBefore(srcTv.getEffectiveFrom()) || sourceDate.isAfter(srcTv.getEffectiveTo())) {
            return "Source date is outside the published timetable effective window.";
        }
        if (source.getDayOfWeek() != sourceDate.getDayOfWeek()) {
            return "Source date weekday does not match the scheduled class day (" + source.getDayOfWeek() + ").";
        }
        if (holidayRepository.existsByHolidayDateAndActiveTrue(sourceDate)) {
            return "Cannot adjust class on an academic calendar holiday (" + sourceDate + ").";
        }
        if (attendanceSessionRepository.findByTimetableEntryIdAndClassDate(source.getId(), sourceDate).isPresent()) {
            return "Attendance has already been recorded for this session on " + sourceDate + "; adjustment blocked.";
        }
        if (overrideRepository.findByOriginalEntryIdAndOverrideDateAndActiveTrue(source.getId(), sourceDate).isPresent()) {
            return "An accepted adjustment override already exists for this session on " + sourceDate + ".";
        }

        if (type == AdjustmentType.PERIOD_EXCHANGE || type == AdjustmentType.LAB_EXCHANGE) {
            if (target == null) {
                return "Target timetable session is required for period/lab exchange.";
            }
            if (target.getId().equals(source.getId())) {
                return "Cannot exchange a class session with itself.";
            }
            if (!target.getFacultyAssignment().getTeacher().getId().equals(receivingTeacher.getId())) {
                return "Target session does not belong to the selected receiving lecturer.";
            }
            if (!policy.isAllowCrossSectionExchange()
                    && !srcTv.getSection().getId().equals(target.getTimetableVersion().getSection().getId())) {
                return "Cross-section exchanges are disabled by institutional policy.";
            }
            LocalDate effTargetDate = targetDate != null ? targetDate : sourceDate;
            if (target.getDayOfWeek() != effTargetDate.getDayOfWeek()) {
                return "Target date weekday does not match the target session day (" + target.getDayOfWeek() + ").";
            }
            if (holidayRepository.existsByHolidayDateAndActiveTrue(effTargetDate)) {
                return "Target date is an academic calendar holiday (" + effTargetDate + ").";
            }
            if (attendanceSessionRepository.findByTimetableEntryIdAndClassDate(target.getId(), effTargetDate).isPresent()) {
                return "Attendance already recorded for target session on " + effTargetDate + ".";
            }
            if (overrideRepository.findByOriginalEntryIdAndOverrideDateAndActiveTrue(target.getId(), effTargetDate).isPresent()) {
                return "Target session already has an accepted override on " + effTargetDate + ".";
            }
            if (type == AdjustmentType.LAB_EXCHANGE
                    && (source.getClassType() != ClassType.LAB || target.getClassType() != ClassType.LAB)
                    && spanPeriods < 2) {
                return "Lab exchange requires laboratory sessions or multi-period span (>= 2).";
            }
        } else if (type == AdjustmentType.SUBJECT_REPLACEMENT) {
            if (proposedSubject == null) {
                return "Proposed replacement subject is required.";
            }
            boolean authorized = assignmentRepository.findBySectionIdAndActiveTrue(srcTv.getSection().getId()).stream()
                    .anyMatch(a -> a.getTeacher().getId().equals(receivingTeacher.getId())
                            && a.getSubject().getId().equals(proposedSubject.getId()));
            if (!authorized) {
                return "Receiving lecturer is not authorized for " + proposedSubject.getCode().value() + " in this section.";
            }
        } else if (type == AdjustmentType.RESCHEDULE) {
            if (proposedPeriod == null || proposedPeriod.getPeriodType() != PeriodType.TEACHING) {
                return "Valid teaching period is required for rescheduling.";
            }
        }

        // Check receiving teacher availability on sourceDate at source period (unless exchanging with that same slot)
        if (type != AdjustmentType.PERIOD_EXCHANGE && type != AdjustmentType.LAB_EXCHANGE && !receivingTeacher.getId().equals(requestingTeacher.getId())) {
            PeriodConfigurationEntity checkPeriod = proposedPeriod != null ? proposedPeriod : source.getPeriod();
            boolean teacherBusyInBase = entryRepository.findPublishedForTeacherInDateRange(receivingTeacher.getId(), sourceDate, sourceDate).stream()
                    .anyMatch(e -> e.getDayOfWeek() == sourceDate.getDayOfWeek()
                            && e.getPeriod().getId().equals(checkPeriod.getId())
                            && overrideRepository.findByOriginalEntryIdAndOverrideDateAndActiveTrue(e.getId(), sourceDate).isEmpty());
            boolean teacherBusyInOverride = overrideRepository.findActiveForEffectiveTeacherOnDate(receivingTeacher.getId(), sourceDate).stream()
                    .anyMatch(o -> o.getEffectivePeriod().getId().equals(checkPeriod.getId()));
            if (teacherBusyInBase || teacherBusyInOverride) {
                return "Receiving lecturer is already scheduled in Period " + checkPeriod.getPeriodNumber() + " on " + sourceDate + ".";
            }
        }
        return null;
    }

    private FacultyAssignmentEntity findMatchingAssignment(
            UUID teacherId,
            UUID subjectId,
            UUID sectionId,
            FacultyAssignmentEntity fallback
    ) {
        return assignmentRepository.findBySectionIdAndActiveTrue(sectionId).stream()
                .filter(a -> a.getTeacher().getId().equals(teacherId) && a.getSubject().getId().equals(subjectId))
                .findFirst()
                .orElse(fallback);
    }

    private Instant computeExpiry(LocalDate sourceDate, LocalTime startTime, int hoursBefore) {
        ZonedDateTime classStart = ZonedDateTime.of(sourceDate, startTime, campusZone);
        return classStart.minusHours(Math.max(0, hoursBefore)).toInstant();
    }

    private ClassAdjustmentPolicyEntity getOrCreatePolicy() {
        return policyRepository.findById(DEFAULT_POLICY_ID).orElseGet(() ->
                policyRepository.save(new ClassAdjustmentPolicyEntity(
                        DEFAULT_POLICY_ID, AdjustmentApprovalMode.MUTUAL_ONLY, false, 1, "SYSTEM", clock.instant())));
    }

    private AdjustmentPolicyDto toPolicyDto(ClassAdjustmentPolicyEntity p) {
        return new AdjustmentPolicyDto(p.getApprovalMode(), p.isAllowCrossSectionExchange(),
                p.getExpiryHoursBeforeClass(), p.getUpdatedBy(), p.getUpdatedAt());
    }

    private ClassAdjustmentDto toDto(ClassAdjustmentRequestEntity r) {
        TimetableEntryEntity s = r.getSourceEntry();
        TimetableVersionEntity tv = s.getTimetableVersion();
        return new ClassAdjustmentDto(
                r.getId(),
                r.getAdjustmentType(),
                r.getRequestStatus(),
                r.getApprovalMode(),
                r.getRequestingTeacher().getId(),
                r.getRequestingTeacher().getFacultyId().value(),
                r.getRequestingTeacher().getFirstName() + " " + r.getRequestingTeacher().getLastName(),
                r.getReceivingTeacher().getId(),
                r.getReceivingTeacher().getFacultyId().value(),
                r.getReceivingTeacher().getFirstName() + " " + r.getReceivingTeacher().getLastName(),
                s.getId(),
                r.getSourceDate(),
                s.getPeriod().getPeriodNumber(),
                s.getStartTime(),
                s.getEndTime(),
                s.getSubject().getCode().value(),
                s.getSubject().getName(),
                tv.getDepartment().getCode().value(),
                tv.getSemester().getSemesterNumber(),
                tv.getSection().getSectionName(),
                r.getTargetEntry() != null ? r.getTargetEntry().getId() : null,
                r.getTargetDate(),
                r.getTargetEntry() != null ? r.getTargetEntry().getSubject().getCode().value() : null,
                r.getProposedPeriod() != null ? r.getProposedPeriod().getId() : null,
                r.getProposedSubject() != null ? r.getProposedSubject().getId() : null,
                r.getProposedSubject() != null ? r.getProposedSubject().getCode().value() : null,
                r.getProposedClassroom() != null ? r.getProposedClassroom().getId() : null,
                r.getSpanPeriods(),
                r.getReason(),
                r.isRequestingConsented(),
                r.isReceivingConsented(),
                r.isAdminApproved(),
                r.isAdminDirected(),
                r.getDecisionNote(),
                r.getConflictReason(),
                r.getExpiresAt(),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }
}
