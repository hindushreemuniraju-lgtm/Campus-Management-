package com.smartcampus.timetable.service;

import com.smartcampus.attendance.persistence.repository.AttendanceSessionJpaRepository;
import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.notification.service.AcademicNotificationEventPublisher;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.TimetableStatus;
import com.smartcampus.timetable.domain.UploadBatchStatus;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ActivityPolicyDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UpdateActivityPolicyRequest;
import com.smartcampus.timetable.dto.TimetableDtos.ArchiveTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.CreateReplacementDraftRequest;
import com.smartcampus.timetable.dto.TimetableDtos.CreateTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.PeriodDto;
import com.smartcampus.timetable.dto.TimetableDtos.PublishTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableConflictDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableDetailDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableEntryDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableOverviewDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableSummaryDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableValidationResultDto;
import com.smartcampus.timetable.dto.TimetableDtos.UpdateDraftMetadataRequest;
import com.smartcampus.timetable.dto.TimetableDtos.UploadBatchDto;
import com.smartcampus.timetable.dto.TimetableDtos.UpsertEntryRequest;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableActivityPolicyEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryFacultyEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import com.smartcampus.timetable.persistence.entity.TimetableUploadBatchEntity;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import com.smartcampus.timetable.persistence.repository.ClassAdjustmentRequestJpaRepository;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableActivityPolicyJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableDateOverrideJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryFacultyJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportJobJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableUploadBatchJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableVersionJpaRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TimetableManagementService {

    private final TimetableVersionJpaRepository versionRepository;
    private final TimetableEntryJpaRepository entryRepository;
    private final TimetableEntryFacultyJpaRepository entryFacultyRepository;
    private final TimetableActivityPolicyJpaRepository activityPolicyRepository;
    private final ClassroomJpaRepository classroomRepository;
    private final PeriodConfigurationJpaRepository periodRepository;
    private final TimetableUploadBatchJpaRepository batchRepository;
    private final TimetableImportJobJpaRepository importJobRepository;
    private final AttendanceSessionJpaRepository attendanceSessionRepository;
    private final ClassAdjustmentRequestJpaRepository adjustmentRequestRepository;
    private final TimetableDateOverrideJpaRepository dateOverrideRepository;
    private final AcademicYearJpaRepository yearRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final SemesterJpaRepository semesterRepository;
    private final SectionJpaRepository sectionRepository;
    private final SubjectJpaRepository subjectRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final TimetableConflictService conflictService;
    private final AuthAuditService auditService;
    private final AcademicNotificationEventPublisher eventPublisher;
    private final Clock clock;

    public TimetableManagementService(
            TimetableVersionJpaRepository versionRepository,
            TimetableEntryJpaRepository entryRepository,
            TimetableEntryFacultyJpaRepository entryFacultyRepository,
            TimetableActivityPolicyJpaRepository activityPolicyRepository,
            ClassroomJpaRepository classroomRepository,
            PeriodConfigurationJpaRepository periodRepository,
            TimetableUploadBatchJpaRepository batchRepository,
            TimetableImportJobJpaRepository importJobRepository,
            AttendanceSessionJpaRepository attendanceSessionRepository,
            ClassAdjustmentRequestJpaRepository adjustmentRequestRepository,
            TimetableDateOverrideJpaRepository dateOverrideRepository,
            AcademicYearJpaRepository yearRepository,
            DepartmentJpaRepository departmentRepository,
            SemesterJpaRepository semesterRepository,
            SectionJpaRepository sectionRepository,
            SubjectJpaRepository subjectRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            TimetableConflictService conflictService,
            AuthAuditService auditService,
            AcademicNotificationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.versionRepository = versionRepository;
        this.entryRepository = entryRepository;
        this.entryFacultyRepository = entryFacultyRepository;
        this.activityPolicyRepository = activityPolicyRepository;
        this.classroomRepository = classroomRepository;
        this.periodRepository = periodRepository;
        this.batchRepository = batchRepository;
        this.importJobRepository = importJobRepository;
        this.attendanceSessionRepository = attendanceSessionRepository;
        this.adjustmentRequestRepository = adjustmentRequestRepository;
        this.dateOverrideRepository = dateOverrideRepository;
        this.yearRepository = yearRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.assignmentRepository = assignmentRepository;
        this.conflictService = conflictService;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TimetableOverviewDto getOverview() {
        List<UploadBatchDto> recent = batchRepository.findTop20ByOrderByUploadedAtDesc().stream()
                .map(b -> new UploadBatchDto(
                        b.getId(), b.getOriginalFilename(), b.getUploadedBy(), b.getUploadedAt(),
                        b.getTotalRows(), b.getValidRows(), b.getInvalidRows(),
                        b.getBatchStatus(), b.getValidationSummary(), b.getTimetableVersionId()))
                .toList();
        return new TimetableOverviewDto(
                versionRepository.countByStatus(TimetableStatus.PUBLISHED),
                versionRepository.countByStatus(TimetableStatus.DRAFT),
                versionRepository.countByStatus(TimetableStatus.ARCHIVED),
                classroomRepository.countByActiveTrue(),
                entryRepository.countPublishedScheduledClasses(),
                recent
        );
    }

    @Transactional(readOnly = true)
    public Page<TimetableSummaryDto> listTimetables(
            UUID academicYearId, UUID departmentId, UUID semesterId, UUID sectionId,
            TimetableStatus status, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by("createdAt").descending()
        );
        return versionRepository.search(academicYearId, departmentId, semesterId, sectionId, status, pageable)
                .map(v -> toSummary(v, entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(v.getId()).size()));
    }

    @Transactional(readOnly = true)
    public List<TimetableSummaryDto> listVersionHistory(UUID versionId) {
        TimetableVersionEntity target = versionRepository.findWithContextById(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
        return versionRepository.findBySectionIdAndAcademicYearIdOrderByVersionNumberDesc(
                        target.getSection().getId(), target.getAcademicYear().getId())
                .stream()
                .map(v -> toSummary(v, entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(v.getId()).size()))
                .toList();
    }

    @Transactional
    public TimetableSummaryDto createDraft(CreateTimetableRequest req, String adminIdentifier) {
        if (req.effectiveTo().isBefore(req.effectiveFrom())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "effectiveTo must be on or after effectiveFrom");
        }
        AcademicYearEntity year = yearRepository.findById(req.academicYearId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year not found"));
        DepartmentEntity dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department not found"));
        SemesterEntity sem = semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Semester not found"));
        SectionEntity sec = sectionRepository.findById(req.sectionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Section not found"));

        validateDatesWithinAcademicPeriod(req.effectiveFrom(), req.effectiveTo(), year);

        int nextVersion = versionRepository.findMaxVersionNumber(sec.getId(), year.getId()) + 1;
        TimetableVersionEntity version = new TimetableVersionEntity(
                UUID.randomUUID(), year, sem, dept, sec, nextVersion,
                req.effectiveFrom(), req.effectiveTo(), TimetableStatus.DRAFT, adminIdentifier
        );
        if (req.copyFromVersionId() != null) {
            versionRepository.findById(req.copyFromVersionId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Source timetable version not found"));
            version.markReplaces(req.copyFromVersionId());
        }
        TimetableVersionEntity saved = versionRepository.save(version);

        int copied = 0;
        if (req.copyFromVersionId() != null) {
            List<TimetableEntryEntity> sourceEntries =
                    entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(req.copyFromVersionId());
            for (TimetableEntryEntity src : sourceEntries) {
                copyEntryWithCoFaculty(src, saved);
                copied++;
            }
        }

        auditService.record(adminIdentifier, saved.getId(), "TIMETABLE_DRAFT_CREATED", "SUCCESS",
                dept.getCode().value() + " Sem " + sem.getSemesterNumber() + " Sec " + sec.getSectionName() + " v" + nextVersion);
        return toSummary(saved, copied);
    }

    @Transactional
    public TimetableSummaryDto createReplacementDraft(
            UUID sourceVersionId,
            CreateReplacementDraftRequest req,
            String adminIdentifier
    ) {
        TimetableVersionEntity source = versionRepository.findWithContextById(sourceVersionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Source timetable not found"));
        if (source.getStatus() == TimetableStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Source timetable is already a DRAFT; edit it directly instead of creating a replacement draft.");
        }

        LocalDate effFrom = req != null && req.effectiveFrom() != null ? req.effectiveFrom() : source.getEffectiveFrom();
        LocalDate effTo = req != null && req.effectiveTo() != null ? req.effectiveTo() : source.getEffectiveTo();
        if (effTo.isBefore(effFrom)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "effectiveTo must be on or after effectiveFrom");
        }
        validateDatesWithinAcademicPeriod(effFrom, effTo, source.getAcademicYear());

        boolean copyEntries = req == null || req.copyEntries() == null || req.copyEntries();
        int nextVersion = versionRepository.findMaxVersionNumber(source.getSection().getId(), source.getAcademicYear().getId()) + 1;

        TimetableVersionEntity draft = new TimetableVersionEntity(
                UUID.randomUUID(), source.getAcademicYear(), source.getSemester(),
                source.getDepartment(), source.getSection(), nextVersion,
                effFrom, effTo, TimetableStatus.DRAFT, adminIdentifier
        );
        draft.markReplaces(source.getId());
        TimetableVersionEntity saved = versionRepository.save(draft);

        int copied = 0;
        if (copyEntries) {
            List<TimetableEntryEntity> sourceEntries =
                    entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(source.getId());
            for (TimetableEntryEntity src : sourceEntries) {
                copyEntryWithCoFaculty(src, saved);
                copied++;
            }
        }

        auditService.record(adminIdentifier, saved.getId(), "TIMETABLE_REPLACEMENT_DRAFT_CREATED", "SUCCESS",
                source.getDepartment().getCode().value() + " Sem " + source.getSemester().getSemesterNumber()
                        + " Sec " + source.getSection().getSectionName()
                        + " v" + nextVersion + " replacing v" + source.getVersionNumber()
                        + " (" + copied + " classes copied)");
        return toSummary(saved, copied);
    }

    @Transactional
    public TimetableSummaryDto updateDraftMetadata(
            UUID versionId,
            UpdateDraftMetadataRequest req,
            String adminIdentifier
    ) {
        if (req.effectiveTo().isBefore(req.effectiveFrom())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "effectiveTo must be on or after effectiveFrom");
        }
        TimetableVersionEntity version = requireEditableDraft(versionId);
        validateDatesWithinAcademicPeriod(req.effectiveFrom(), req.effectiveTo(), version.getAcademicYear());

        version.updateEffectiveDates(req.effectiveFrom(), req.effectiveTo());
        TimetableVersionEntity saved = versionRepository.save(version);
        int entryCount = entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(versionId).size();

        auditService.record(adminIdentifier, versionId, "TIMETABLE_DRAFT_UPDATED", "SUCCESS",
                "v" + saved.getVersionNumber() + " dates " + req.effectiveFrom() + " to " + req.effectiveTo());
        return toSummary(saved, entryCount);
    }

    @Transactional
    public void deleteDraft(UUID versionId, String adminIdentifier) {
        TimetableVersionEntity version = versionRepository.findByIdForUpdate(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
        if (version.getStatus() != TimetableStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only unused DRAFT timetables can be permanently deleted. Archive published timetables to preserve history.");
        }

        long dependentCount = countDependentRecords(versionId);
        if (dependentCount > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot permanently delete this timetable draft because " + dependentCount
                            + " dependent academic or version record(s) reference it.");
        }

        List<TimetableImportJobEntity> linkedJobs = importJobRepository.findByTimetableVersionId(versionId);
        for (TimetableImportJobEntity job : linkedJobs) {
            if (job.getJobStatus() == ImportJobStatus.PUBLISHED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cannot delete timetable draft linked to a PUBLISHED import job.");
            }
            job.setTimetableVersionId(null);
            importJobRepository.save(job);
        }

        List<TimetableUploadBatchEntity> linkedBatches = batchRepository.findByTimetableVersionId(versionId);
        for (TimetableUploadBatchEntity batch : linkedBatches) {
            batch.clearTimetableVersionLink();
            batchRepository.save(batch);
        }

        int entryCount = entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(versionId).size();
        String auditSummary = version.getDepartment().getCode().value()
                + " Sem " + version.getSemester().getSemesterNumber()
                + " Sec " + version.getSection().getSectionName()
                + " v" + version.getVersionNumber()
                + " (" + entryCount + " draft entries removed)";

        versionRepository.delete(version);
        auditService.record(adminIdentifier, versionId, "TIMETABLE_DRAFT_DELETED", "SUCCESS", auditSummary);
    }

    @Transactional
    public TimetableSummaryDto archive(UUID versionId, ArchiveTimetableRequest req, String adminIdentifier) {
        TimetableVersionEntity version = versionRepository.findByIdForUpdate(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
        if (version.getStatus() != TimetableStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only PUBLISHED timetables can be archived.");
        }

        String reason = req != null && req.reason() != null && !req.reason().isBlank()
                ? req.reason().trim()
                : "Archived by administrator";
        if (reason.length() > 255) {
            reason = reason.substring(0, 255);
        }

        version.archive(adminIdentifier, clock.instant(), reason, null);
        TimetableVersionEntity saved = versionRepository.save(version);
        int entryCount = entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(versionId).size();

        auditService.record(adminIdentifier, versionId, "TIMETABLE_ARCHIVED", "SUCCESS",
                saved.getDepartment().getCode().value() + " Sem " + saved.getSemester().getSemesterNumber()
                        + " Sec " + saved.getSection().getSectionName()
                        + " v" + saved.getVersionNumber() + " · Reason: " + reason);
        return toSummary(saved, entryCount);
    }

    @Transactional
    public void discardUploadBatch(UUID batchId, String adminIdentifier) {
        TimetableUploadBatchEntity batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Upload batch not found"));
        if (batch.getBatchStatus() == UploadBatchStatus.CONFIRMED || batch.getTimetableVersionId() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Confirmed upload batches linked to a timetable cannot be discarded.");
        }
        String summary = batch.getOriginalFilename() + " (" + batch.getBatchStatus() + ")";
        batchRepository.delete(batch);
        auditService.record(adminIdentifier, batchId, "TIMETABLE_UPLOAD_BATCH_DISCARDED", "SUCCESS", summary);
    }

    @Transactional(readOnly = true)
    public java.util.Optional<TimetableStatus> findVersionStatus(UUID versionId) {
        return versionRepository.findById(versionId).map(TimetableVersionEntity::getStatus);
    }

    @Transactional(readOnly = true)
    public TimetableDetailDto getDetail(UUID versionId) {
        TimetableVersionEntity version = versionRepository.findWithContextById(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
        List<TimetableEntryDto> entries = entryRepository
                .findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(versionId)
                .stream().map(this::toEntryDto).toList();
        List<PeriodDto> periods = periodRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
                .map(p -> new PeriodDto(p.getId(), p.getPeriodNumber(), p.getLabel(), p.getStartTime(), p.getEndTime(), p.getPeriodType(), p.getDisplayOrder(), p.isActive()))
                .toList();
        return new TimetableDetailDto(toSummary(version, entries.size()), entries, periods);
    }

    @Transactional(readOnly = true)
    public List<ActivityPolicyDto> listActivityPolicies() {
        return activityPolicyRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(p -> p.getClassType().ordinal()))
                .map(p -> new ActivityPolicyDto(p.getClassType(), p.isAllowWithoutFaculty(),
                        p.isRequiresAdminConfirmation(), p.getDescription(), p.getUpdatedBy(), p.getUpdatedAt()))
                .toList();
    }

    @Transactional
    public ActivityPolicyDto updateActivityPolicy(
            ClassType classType,
            UpdateActivityPolicyRequest req,
            String adminIdentifier
    ) {
        if ((classType == ClassType.LECTURE || classType == ClassType.LAB) && req.allowWithoutFaculty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Core teaching slots (" + classType + ") must always have at least one assigned faculty member.");
        }
        TimetableActivityPolicyEntity policy = activityPolicyRepository.findById(classType)
                .orElseGet(() -> new TimetableActivityPolicyEntity(
                        classType, req.allowWithoutFaculty(), true,
                        "Institutional policy for " + classType, adminIdentifier, clock.instant()));
        policy.update(req.allowWithoutFaculty(),
                req.requiresAdminConfirmation() == null || req.requiresAdminConfirmation(),
                adminIdentifier, clock.instant());
        TimetableActivityPolicyEntity saved = activityPolicyRepository.save(policy);
        auditService.record(adminIdentifier, null, "TIMETABLE_ACTIVITY_POLICY_UPDATED", "SUCCESS",
                classType + " allowWithoutFaculty=" + saved.isAllowWithoutFaculty());
        return new ActivityPolicyDto(saved.getClassType(), saved.isAllowWithoutFaculty(),
                saved.isRequiresAdminConfirmation(), saved.getDescription(), saved.getUpdatedBy(), saved.getUpdatedAt());
    }

    @Transactional
    public TimetableEntryDto addEntry(UUID versionId, UpsertEntryRequest req, String adminIdentifier) {
        TimetableVersionEntity version = requireEditableDraft(versionId);
        PeriodConfigurationEntity period = periodRepository.findById(req.periodId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Period not found"));
        SubjectEntity subject = subjectRepository.findById(req.subjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subject not found"));
        ClassroomEntity classroom = classroomRepository.findById(req.classroomId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Classroom not found"));

        if (entryRepository.existsByTimetableVersionIdAndDayOfWeekAndPeriodId(versionId, req.dayOfWeek(), period.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This timetable draft already has an entry for " + req.dayOfWeek() + " period " + period.getPeriodNumber());
        }

        FacultyAssignmentEntity assignment = null;
        String exemptConfirmedBy = null;
        if (req.facultyAssignmentId() != null) {
            assignment = assignmentRepository.findById(req.facultyAssignmentId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faculty assignment not found"));
        } else {
            validateFacultyExemptionAllowed(req.classType(), req.confirmNoFaculty());
            exemptConfirmedBy = adminIdentifier;
        }

        List<FacultyAssignmentEntity> coFaculty = resolveCoFacultyAssignments(assignment, req.additionalFacultyAssignmentIds());

        List<TimetableConflictDto> conflicts = conflictService.validateCandidateEntry(
                version, null, req.dayOfWeek(), period, assignment, coFaculty, classroom,
                subject, req.classType(), exemptConfirmedBy);
        if (!conflicts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflicts.get(0).message());
        }

        TimetableEntryEntity entity = new TimetableEntryEntity(
                UUID.randomUUID(), version, req.dayOfWeek(), period,
                period.getStartTime(), period.getEndTime(), subject, assignment,
                classroom, req.classType(), req.notes()
        );
        if (exemptConfirmedBy != null) {
            entity.confirmFacultyExemption(exemptConfirmedBy, clock.instant());
        }
        if (req.spanGroupId() != null || req.blockStartTime() != null || req.blockEndTime() != null) {
            entity.setBlockTiming(req.spanGroupId(), req.blockStartTime(), req.blockEndTime());
        }
        TimetableEntryEntity saved = entryRepository.save(entity);
        persistCoFaculty(saved, coFaculty);

        auditService.record(adminIdentifier, versionId, "TIMETABLE_ENTRY_ADDED", "SUCCESS",
                req.dayOfWeek() + " P" + period.getPeriodNumber() + " " + subject.getCode().value()
                        + (coFaculty.isEmpty() ? "" : " (+" + coFaculty.size() + " co-faculty)")
                        + (exemptConfirmedBy != null ? " [no-faculty confirmed]" : ""));
        return toEntryDto(saved);
    }

    @Transactional
    public TimetableEntryDto updateEntry(UUID versionId, UUID entryId, UpsertEntryRequest req, String adminIdentifier) {
        TimetableVersionEntity version = requireEditableDraft(versionId);
        TimetableEntryEntity entry = entryRepository.findById(entryId)
                .filter(e -> e.getTimetableVersion().getId().equals(versionId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable entry not found"));

        PeriodConfigurationEntity period = periodRepository.findById(req.periodId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Period not found"));
        SubjectEntity subject = subjectRepository.findById(req.subjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subject not found"));
        ClassroomEntity classroom = classroomRepository.findById(req.classroomId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Classroom not found"));

        FacultyAssignmentEntity assignment = null;
        String exemptConfirmedBy = null;
        if (req.facultyAssignmentId() != null) {
            assignment = assignmentRepository.findById(req.facultyAssignmentId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faculty assignment not found"));
        } else {
            validateFacultyExemptionAllowed(req.classType(), req.confirmNoFaculty());
            exemptConfirmedBy = adminIdentifier;
        }

        List<FacultyAssignmentEntity> coFaculty = resolveCoFacultyAssignments(assignment, req.additionalFacultyAssignmentIds());

        List<TimetableConflictDto> conflicts = conflictService.validateCandidateEntry(
                version, entryId, req.dayOfWeek(), period, assignment, coFaculty, classroom,
                subject, req.classType(), exemptConfirmedBy);
        if (!conflicts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflicts.get(0).message());
        }

        entry.updateSlot(req.dayOfWeek(), period, subject, assignment, classroom, req.classType(), req.notes());
        if (exemptConfirmedBy != null) {
            entry.confirmFacultyExemption(exemptConfirmedBy, clock.instant());
        } else {
            entry.clearFacultyExemption();
        }
        if (req.spanGroupId() != null || req.blockStartTime() != null || req.blockEndTime() != null) {
            entry.setBlockTiming(req.spanGroupId(), req.blockStartTime(), req.blockEndTime());
        }
        TimetableEntryEntity saved = entryRepository.save(entry);
        entryFacultyRepository.deleteByTimetableEntryId(entryId);
        persistCoFaculty(saved, coFaculty);

        auditService.record(adminIdentifier, versionId, "TIMETABLE_ENTRY_UPDATED", "SUCCESS", entryId.toString());
        return toEntryDto(saved);
    }

    @Transactional
    public void deleteEntry(UUID versionId, UUID entryId, String adminIdentifier) {
        requireEditableDraft(versionId);
        TimetableEntryEntity entry = entryRepository.findById(entryId)
                .filter(e -> e.getTimetableVersion().getId().equals(versionId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable entry not found"));

        long dependentEntryRefs = attendanceSessionRepository.countByTimetableEntryId(entryId)
                + adjustmentRequestRepository.countByEntryId(entryId)
                + dateOverrideRepository.countByEntryId(entryId);
        if (dependentEntryRefs > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot remove this scheduled class because " + dependentEntryRefs
                            + " attendance or adjustment record(s) reference it.");
        }

        entryRepository.delete(entry);
        auditService.record(adminIdentifier, versionId, "TIMETABLE_ENTRY_DELETED", "SUCCESS",
                entry.getDayOfWeek() + " P" + entry.getPeriod().getPeriodNumber() + " " + entry.getSubject().getCode().value());
    }

    @Transactional(readOnly = true)
    public TimetableValidationResultDto validateDraft(UUID versionId) {
        TimetableVersionEntity version = versionRepository.findWithContextById(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
        List<TimetableEntryEntity> entries = entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(versionId);
        List<TimetableConflictDto> conflicts = conflictService.validateVersion(version, entries);
        return new TimetableValidationResultDto(conflicts.isEmpty(), conflicts);
    }

    @Transactional
    public TimetableSummaryDto publish(UUID versionId, String adminIdentifier) {
        return publish(versionId, null, adminIdentifier);
    }

    @Transactional
    public TimetableSummaryDto publish(UUID versionId, PublishTimetableRequest req, String adminIdentifier) {
        TimetableVersionEntity version = versionRepository.findByIdForUpdate(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
        if (version.getStatus() != TimetableStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only DRAFT timetables can be published");
        }
        validateDatesWithinAcademicPeriod(version.getEffectiveFrom(), version.getEffectiveTo(), version.getAcademicYear());

        List<TimetableEntryEntity> entries = entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(versionId);
        if (entries.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot publish an empty timetable draft");
        }

        boolean replaceOverlapping = req != null && Boolean.TRUE.equals(req.replaceOverlappingPublished());
        List<TimetableVersionEntity> overlappingPublished = versionRepository.findOverlappingPublishedForSection(
                version.getSection().getId(), version.getEffectiveFrom(), version.getEffectiveTo(), version.getId());

        if (!overlappingPublished.isEmpty() && !replaceOverlapping) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Another published timetable version (v" + overlappingPublished.get(0).getVersionNumber()
                            + ") already covers these effective dates for this section. Use Replace Published to archive it atomically.");
        }

        Set<UUID> replacingIds = replaceOverlapping
                ? overlappingPublished.stream().map(TimetableVersionEntity::getId).collect(Collectors.toSet())
                : Set.of();

        List<TimetableConflictDto> conflicts = conflictService.validateVersion(version, entries, replacingIds);
        if (!conflicts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflicts.get(0).message());
        }

        Instant now = clock.instant();
        if (replaceOverlapping && !overlappingPublished.isEmpty()) {
            String archiveReason = req.archiveReason() != null && !req.archiveReason().isBlank()
                    ? req.archiveReason().trim()
                    : "Replaced by timetable version v" + version.getVersionNumber();
            if (archiveReason.length() > 255) {
                archiveReason = archiveReason.substring(0, 255);
            }
            for (TimetableVersionEntity oldPub : overlappingPublished) {
                TimetableVersionEntity lockedOld = versionRepository.findByIdForUpdate(oldPub.getId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Published timetable not found"));
                if (lockedOld.getStatus() == TimetableStatus.PUBLISHED) {
                    lockedOld.archive(adminIdentifier, now, archiveReason, version.getId());
                    versionRepository.save(lockedOld);
                    auditService.record(adminIdentifier, lockedOld.getId(), "TIMETABLE_ARCHIVED_BY_REPLACEMENT", "SUCCESS",
                            "v" + lockedOld.getVersionNumber() + " replaced by v" + version.getVersionNumber());
                }
            }
            if (version.getReplacesVersionId() == null) {
                version.markReplaces(overlappingPublished.get(0).getId());
            }
        }

        version.publish(adminIdentifier, now);
        TimetableVersionEntity saved = versionRepository.save(version);
        Set<UUID> coTeacherIds = entries.isEmpty()
                ? Set.of()
                : entryFacultyRepository.findByTimetableEntryIdInOrderByDisplayOrderAsc(
                                entries.stream().map(TimetableEntryEntity::getId).toList())
                        .stream()
                        .map(ef -> ef.getFacultyAssignment().getTeacher().getId())
                        .collect(Collectors.toSet());
        eventPublisher.publishTimetablePublished(saved, entries, coTeacherIds);
        auditService.record(adminIdentifier, versionId,
                replaceOverlapping && !overlappingPublished.isEmpty() ? "TIMETABLE_PUBLISHED_REPLACEMENT" : "TIMETABLE_PUBLISHED",
                "SUCCESS",
                "v" + saved.getVersionNumber() + " (" + entries.size() + " classes)");
        return toSummary(saved, entries.size());
    }

    private long countDependentRecords(UUID versionId) {
        long attendanceCount = attendanceSessionRepository.countByTimetableVersionId(versionId);
        long adjustmentCount = adjustmentRequestRepository.countByTimetableVersionId(versionId);
        long overrideCount = dateOverrideRepository.countByTimetableVersionId(versionId);
        long childVersionCount = (versionRepository.existsByReplacesVersionId(versionId) ? 1L : 0L)
                + (versionRepository.existsByReplacedByVersionId(versionId) ? 1L : 0L);
        return attendanceCount + adjustmentCount + overrideCount + childVersionCount;
    }

    private TimetableVersionEntity requireEditableDraft(UUID versionId) {
        TimetableVersionEntity version = versionRepository.findWithContextById(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
        if (version.getStatus() != TimetableStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Published or archived timetables cannot be modified directly; create a new draft version");
        }
        return version;
    }

    public static void validateDatesWithinAcademicPeriod(LocalDate from, LocalDate to, AcademicYearEntity year) {
        if (from == null || to == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Both effectiveFrom and effectiveTo dates are required (ISO YYYY-MM-DD).");
        }
        if (to.isBefore(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "effectiveTo (" + to + ") must be on or after effectiveFrom (" + from + ").");
        }
        if (year != null && year.getPeriod() != null) {
            LocalDate start = year.getPeriod().getStartDate();
            LocalDate end = year.getPeriod().getEndDate();
            if (from.isBefore(start) || to.isAfter(end)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Effective dates (" + from + " to " + to + ") must fall within academic year "
                                + year.getYearLabel() + " (" + start + " to " + end + ", inclusive).");
            }
        }
    }

    public TimetableSummaryDto toSummary(TimetableVersionEntity v, int entryCount) {
        long dependentCount = countDependentRecords(v.getId());
        boolean deletable = v.getStatus() == TimetableStatus.DRAFT && dependentCount == 0L;
        return new TimetableSummaryDto(
                v.getId(),
                v.getAcademicYear().getId(),
                v.getAcademicYear().getYearLabel(),
                v.getDepartment().getId(),
                v.getDepartment().getCode().value(),
                v.getSemester().getId(),
                v.getSemester().getSemesterNumber(),
                v.getSection().getId(),
                v.getSection().getSectionName(),
                v.getVersionNumber(),
                v.getEffectiveFrom(),
                v.getEffectiveTo(),
                v.getStatus(),
                v.getCreatedBy(),
                v.getPublishedBy(),
                v.getPublishedAt(),
                entryCount,
                v.getArchivedBy(),
                v.getArchivedAt(),
                v.getArchiveReason(),
                v.getReplacesVersionId(),
                v.getReplacedByVersionId(),
                dependentCount,
                deletable
        );
    }

    public TimetableEntryDto toEntryDto(TimetableEntryEntity e) {
        List<TimetableEntryFacultyEntity> coRows =
                entryFacultyRepository.findByTimetableEntryIdOrderByDisplayOrderAsc(e.getId());
        List<UUID> extraIds = coRows.stream().map(r -> r.getFacultyAssignment().getId()).toList();
        List<String> coLabels = coRows.stream()
                .map(r -> r.getFacultyAssignment().getTeacher().getFacultyId().value()
                        + " (" + r.getFacultyAssignment().getTeacher().getFirstName() + " "
                        + r.getFacultyAssignment().getTeacher().getLastName() + ")")
                .toList();
        boolean hasFaculty = e.getFacultyAssignment() != null;
        return new TimetableEntryDto(
                e.getId(),
                e.getDayOfWeek(),
                e.getPeriod().getId(),
                e.getPeriod().getPeriodNumber(),
                e.getPeriod().getLabel(),
                e.getStartTime(),
                e.getEndTime(),
                e.getSubject().getId(),
                e.getSubject().getCode().value(),
                e.getSubject().getName(),
                hasFaculty ? e.getFacultyAssignment().getId() : null,
                hasFaculty ? e.getFacultyAssignment().getTeacher().getFacultyId().value() : "",
                hasFaculty
                        ? e.getFacultyAssignment().getTeacher().getFirstName() + " " + e.getFacultyAssignment().getTeacher().getLastName()
                        : "Activity (No faculty confirmed)",
                extraIds,
                coLabels,
                e.getClassroom().getId(),
                e.getClassroom().getRoomCode(),
                e.getClassroom().getRoomName(),
                e.getClassType(),
                e.getNotes(),
                e.getFacultyExemptConfirmedBy() != null,
                e.getSpanGroupId(),
                e.getBlockStartTime(),
                e.getBlockEndTime()
        );
    }

    private void validateFacultyExemptionAllowed(ClassType classType, Boolean confirmNoFaculty) {
        if (!classType.isActivity()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A faculty assignment is mandatory for " + classType + " slots.");
        }
        TimetableActivityPolicyEntity policy = activityPolicyRepository.findById(classType).orElse(null);
        if (policy == null || !policy.isAllowWithoutFaculty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Institutional policy currently requires a faculty assignment for " + classType + ".");
        }
        if (policy.isRequiresAdminConfirmation() && !Boolean.TRUE.equals(confirmNoFaculty)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Explicit administrator confirmation is required to schedule " + classType + " without faculty.");
        }
    }

    private List<FacultyAssignmentEntity> resolveCoFacultyAssignments(
            FacultyAssignmentEntity primary,
            List<UUID> additionalIds
    ) {
        if (additionalIds == null || additionalIds.isEmpty()) return List.of();
        List<FacultyAssignmentEntity> resolved = new java.util.ArrayList<>();
        Set<UUID> seen = new java.util.LinkedHashSet<>();
        if (primary != null) seen.add(primary.getId());
        for (UUID extraId : additionalIds) {
            if (extraId == null || !seen.add(extraId)) continue;
            FacultyAssignmentEntity extra = assignmentRepository.findById(extraId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Co-faculty assignment not found: " + extraId));
            resolved.add(extra);
        }
        return resolved;
    }

    private void persistCoFaculty(TimetableEntryEntity entry, List<FacultyAssignmentEntity> coFaculty) {
        int order = 1;
        for (FacultyAssignmentEntity extra : coFaculty) {
            entryFacultyRepository.save(new TimetableEntryFacultyEntity(UUID.randomUUID(), entry, extra, order++));
        }
    }

    private void copyEntryWithCoFaculty(TimetableEntryEntity src, TimetableVersionEntity targetVersion) {
        TimetableEntryEntity copy = new TimetableEntryEntity(
                UUID.randomUUID(), targetVersion, src.getDayOfWeek(), src.getPeriod(),
                src.getStartTime(), src.getEndTime(), src.getSubject(),
                src.getFacultyAssignment(), src.getClassroom(), src.getClassType(), src.getNotes()
        );
        if (src.getFacultyExemptConfirmedBy() != null) {
            copy.confirmFacultyExemption(src.getFacultyExemptConfirmedBy(), src.getFacultyExemptConfirmedAt());
        }
        if (src.getSpanGroupId() != null || src.getBlockStartTime() != null || src.getBlockEndTime() != null) {
            copy.setBlockTiming(src.getSpanGroupId(), src.getBlockStartTime(), src.getBlockEndTime());
        }
        TimetableEntryEntity savedCopy = entryRepository.save(copy);
        List<TimetableEntryFacultyEntity> coRows =
                entryFacultyRepository.findByTimetableEntryIdOrderByDisplayOrderAsc(src.getId());
        for (TimetableEntryFacultyEntity cr : coRows) {
            entryFacultyRepository.save(new TimetableEntryFacultyEntity(
                    UUID.randomUUID(), savedCopy, cr.getFacultyAssignment(), cr.getDisplayOrder()));
        }
    }
}
