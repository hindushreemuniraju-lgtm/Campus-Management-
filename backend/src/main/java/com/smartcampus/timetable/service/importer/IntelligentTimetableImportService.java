package com.smartcampus.timetable.service.importer;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.TimetableAliasType;
import com.smartcampus.timetable.dto.IntelligentImportDtos.CreateTimetableAliasRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportEntryDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportJobDetailDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportJobSummaryDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.TimetableAliasDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UpdateImportContextRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UpdateImportEntryRequest;
import com.smartcampus.timetable.dto.TimetableDtos.CreateTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableConflictDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableSummaryDto;
import com.smartcampus.timetable.dto.TimetableDtos.UpsertEntryRequest;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableAliasEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableAliasJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportJobJpaRepository;
import com.smartcampus.timetable.service.TimetableConflictService;
import com.smartcampus.timetable.service.TimetableManagementService;
import com.smartcampus.timetable.service.importer.SecureTimetableFileService.ValidatedUpload;
import com.smartcampus.timetable.service.importer.TimetableDocumentExtractor.ExtractionOutput;
import com.smartcampus.timetable.service.importer.TimetableTextParser.RawSlotCandidate;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IntelligentTimetableImportService {

    private static final Logger log = LoggerFactory.getLogger(IntelligentTimetableImportService.class);

    private final TimetableImportJobJpaRepository jobRepository;
    private final TimetableImportEntryJpaRepository entryRepository;
    private final TimetableAliasJpaRepository aliasRepository;
    private final SecureTimetableFileService fileService;
    private final TimetableDocumentExtractor extractor;
    private final TimetableDatabaseMatcher matcher;
    private final OcrEngine ocrEngine;
    private final SubjectJpaRepository subjectRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final ClassroomJpaRepository classroomRepository;
    private final PeriodConfigurationJpaRepository periodRepository;
    private final AcademicYearJpaRepository yearRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final SemesterJpaRepository semesterRepository;
    private final SectionJpaRepository sectionRepository;
    private final TimetableConflictService conflictService;
    private final TimetableManagementService managementService;
    private final AuthAuditService auditService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate txTemplate;
    private final Clock clock;
    private final long retentionHours;
    private final ExecutorService executor;
    private final Map<UUID, Future<?>> activeFutures = new java.util.concurrent.ConcurrentHashMap<>();

    public IntelligentTimetableImportService(
            TimetableImportJobJpaRepository jobRepository,
            TimetableImportEntryJpaRepository entryRepository,
            TimetableAliasJpaRepository aliasRepository,
            SecureTimetableFileService fileService,
            TimetableDocumentExtractor extractor,
            TimetableDatabaseMatcher matcher,
            OcrEngine ocrEngine,
            SubjectJpaRepository subjectRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            ClassroomJpaRepository classroomRepository,
            PeriodConfigurationJpaRepository periodRepository,
            AcademicYearJpaRepository yearRepository,
            DepartmentJpaRepository departmentRepository,
            SemesterJpaRepository semesterRepository,
            SectionJpaRepository sectionRepository,
            TimetableConflictService conflictService,
            TimetableManagementService managementService,
            AuthAuditService auditService,
            ObjectMapper objectMapper,
            PlatformTransactionManager txManager,
            Clock clock,
            @Value("${smartcampus.timetable.import-jobs.job-retention-hours:24}") long retentionHours,
            @Value("${smartcampus.timetable.import-jobs.worker-threads:2}") int workerThreads
    ) {
        this.jobRepository = jobRepository;
        this.entryRepository = entryRepository;
        this.aliasRepository = aliasRepository;
        this.fileService = fileService;
        this.extractor = extractor;
        this.matcher = matcher;
        this.ocrEngine = ocrEngine;
        this.subjectRepository = subjectRepository;
        this.assignmentRepository = assignmentRepository;
        this.classroomRepository = classroomRepository;
        this.periodRepository = periodRepository;
        this.yearRepository = yearRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.conflictService = conflictService;
        this.managementService = managementService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.txTemplate = new TransactionTemplate(txManager);
        this.clock = clock;
        this.retentionHours = Math.max(1, retentionHours);
        this.executor = Executors.newFixedThreadPool(Math.max(1, Math.min(workerThreads, 4)));
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    public ImportJobDetailDto submitImportJob(
            MultipartFile file,
            UUID academicYearId,
            UUID departmentId,
            UUID semesterId,
            UUID sectionId,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            String selectedPages,
            String adminIdentifier,
            boolean synchronousForTest
    ) {
        ValidatedUpload upload = fileService.validateAndStore(file);
        Instant now = clock.instant();
        UUID jobId = UUID.randomUUID();
        TimetableImportJobEntity job = new TimetableImportJobEntity(
                jobId,
                upload.originalFilename(),
                upload.detectedMimeType(),
                upload.sourceFormat(),
                upload.sizeBytes(),
                upload.sha256Hex(),
                upload.tempStorageKey(),
                1,
                selectedPages,
                academicYearId,
                departmentId,
                semesterId,
                sectionId,
                effectiveFrom,
                effectiveTo,
                ImportJobStatus.UPLOADED,
                adminIdentifier,
                now,
                now.plus(Duration.ofHours(retentionHours))
        );
        jobRepository.save(job);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_OCR_JOB_CREATED", "SUCCESS", upload.sourceFormat().name());

        if (synchronousForTest) {
            processJobInternal(jobId);
        } else {
            Future<?> f = executor.submit(() -> processJobInternal(jobId));
            activeFutures.put(jobId, f);
        }
        return getJobDetail(jobId);
    }

    public void processJobInternal(UUID jobId) {
        try {
            TimetableImportJobEntity job = txTemplate.execute(status -> {
                TimetableImportJobEntity j = jobRepository.findById(jobId).orElse(null);
                if (j == null || j.getJobStatus() == ImportJobStatus.CANCELLED || j.getJobStatus() == ImportJobStatus.EXPIRED) {
                    return null;
                }
                j.setJobStatus(ImportJobStatus.PROCESSING);
                j.setProgressPercent(15);
                j.setUpdatedAt(clock.instant());
                return jobRepository.save(j);
            });
            if (job == null) return;

            byte[] bytes = fileService.readStoredBytes(job.getTempStorageKey());
            ExtractionOutput output = extractor.extract(job.getSourceFormat(), bytes, job.getSelectedPages());

            txTemplate.executeWithoutResult(status -> {
                TimetableImportJobEntity j = jobRepository.findById(jobId).orElseThrow();
                if (j.getJobStatus() == ImportJobStatus.CANCELLED) {
                    return;
                }
                Instant now = clock.instant();
                j.setPageCount(output.totalPages());
                j.setExtractionMethod(output.extractionMethod());
                j.setExtractedInstitutionName(output.metadata().institutionName());
                j.setWarningsJson(writeJson(output.warnings()));
                j.setProgressPercent(70);

                // Auto-fill academic context hints if admin did not pre-select them
                autoFillContextHints(j, output);

                entryRepository.deleteByImportJobId(jobId);
                List<SubjectEntity> subjects = subjectRepository.findAll();
                List<FacultyAssignmentEntity> assignments = loadScopedAssignments(j);
                List<ClassroomEntity> classrooms = classroomRepository.findAll();
                List<PeriodConfigurationEntity> periods = periodRepository.findByActiveTrueOrderByDisplayOrderAsc();

                List<TimetableImportEntryEntity> savedEntries = new ArrayList<>();
                int idx = 0;
                for (RawSlotCandidate slot : output.slots()) {
                    TimetableImportEntryEntity entry = new TimetableImportEntryEntity(
                            UUID.randomUUID(),
                            jobId,
                            idx++,
                            slot.pageNumber(),
                            ImportMatchStatus.UNRECOGNIZED,
                            now
                    );
                    entry.setRawDayText(slot.rawDayText());
                    entry.setRawPeriodText(slot.rawPeriodText());
                    entry.setRawTimeText(slot.rawTimeText());
                    entry.setRawSubjectText(slot.rawSubjectText());
                    entry.setRawFacultyText(slot.rawFacultyText());
                    entry.setRawRoomText(slot.rawRoomText());
                    entry.setRawClassTypeText(slot.rawClassTypeText());
                    entry.setRawBatchText(slot.rawBatchText());
                    entry.setDayOfWeek(slot.parsedDay());
                    entry.setStartTime(slot.parsedStartTime());
                    entry.setEndTime(slot.parsedEndTime());
                    entry.setBreakSlot(slot.breakSlot());
                    entry.setSpanPeriods(slot.spanPeriods());

                    matcher.matchEntry(entry, j.getDepartmentId(), subjects, assignments, classrooms, periods, now);
                    savedEntries.add(entryRepository.save(entry));
                }

                recomputeJobStatus(j, savedEntries, now);
                j.setProgressPercent(100);
                jobRepository.save(j);
            });
        } catch (Exception ex) {
            log.warn("Timetable import job {} failed: {}", jobId, ex.getMessage());
            txTemplate.executeWithoutResult(status -> {
                jobRepository.findById(jobId).ifPresent(j -> {
                    j.setJobStatus(ImportJobStatus.FAILED);
                    j.setProgressPercent(100);
                    j.setErrorCode("EXTRACTION_FAILED");
                    j.setErrorMessage(ex.getMessage() != null ? ex.getMessage() : "Unable to process uploaded timetable document.");
                    j.setUpdatedAt(clock.instant());
                    jobRepository.save(j);
                });
            });
        } finally {
            activeFutures.remove(jobId);
        }
    }

    @Transactional(readOnly = true)
    public Page<ImportJobSummaryDto> listJobs(int page, int size) {
        return jobRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50)))
                .map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public ImportJobDetailDto getJobDetail(UUID jobId) {
        TimetableImportJobEntity job = requireJob(jobId);
        List<ImportEntryDto> entries = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId)
                .stream().map(this::toEntryDto).toList();
        return new ImportJobDetailDto(toSummary(job), readStringList(job.getWarningsJson()), entries, ocrEngine.isAvailable());
    }

    @Transactional(readOnly = true)
    public byte[] loadSourceDocument(UUID jobId) {
        TimetableImportJobEntity job = requireJob(jobId);
        if (job.getTempStorageKey() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Original source document has expired or been cleaned up.");
        }
        try {
            return fileService.readStoredBytes(job.getTempStorageKey());
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Original source document is unavailable.");
        }
    }

    @Transactional(readOnly = true)
    public String getJobMimeType(UUID jobId) {
        return requireJob(jobId).getDetectedMimeType();
    }

    @Transactional
    public ImportJobDetailDto updateContext(UUID jobId, UpdateImportContextRequest req) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        job.setAcademicYearId(req.academicYearId());
        job.setDepartmentId(req.departmentId());
        job.setSemesterId(req.semesterId());
        job.setSectionId(req.sectionId());
        job.setEffectiveFrom(req.effectiveFrom());
        job.setEffectiveTo(req.effectiveTo());

        Instant now = clock.instant();
        List<SubjectEntity> subjects = subjectRepository.findAll();
        List<FacultyAssignmentEntity> assignments = loadScopedAssignments(job);
        List<ClassroomEntity> classrooms = classroomRepository.findAll();
        List<PeriodConfigurationEntity> periods = periodRepository.findByActiveTrueOrderByDisplayOrderAsc();

        List<TimetableImportEntryEntity> entries = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        for (TimetableImportEntryEntity entry : entries) {
            if (!entry.isResolvedByAdmin()) {
                matcher.matchEntry(entry, job.getDepartmentId(), subjects, assignments, classrooms, periods, now);
                entryRepository.save(entry);
            }
        }
        recomputeJobStatus(job, entries, now);
        jobRepository.save(job);
        return getJobDetail(jobId);
    }

    @Transactional
    public ImportJobDetailDto updateEntry(UUID jobId, UUID entryId, UpdateImportEntryRequest req, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        TimetableImportEntryEntity entry = entryRepository.findById(entryId)
                .filter(e -> e.getImportJobId().equals(jobId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import entry not found"));

        Instant now = clock.instant();
        entry.setDayOfWeek(req.dayOfWeek());
        entry.setPeriodId(req.periodId());
        if (req.periodId() != null) {
            periodRepository.findById(req.periodId()).ifPresent(p -> {
                entry.setStartTime(p.getStartTime());
                entry.setEndTime(p.getEndTime());
            });
        }
        entry.setSubjectId(req.subjectId());
        entry.setFacultyAssignmentId(req.facultyAssignmentId());
        entry.setClassroomId(req.classroomId());
        entry.setClassType(req.classType() != null ? req.classType() : ClassType.LECTURE);
        if (req.breakSlot() != null) entry.setBreakSlot(req.breakSlot());
        if (req.spanPeriods() != null) entry.setSpanPeriods(req.spanPeriods());
        entry.setResolvedByAdmin(true);

        if (entry.isBreakSlot()) {
            entry.setMatchStatus(ImportMatchStatus.BREAK_IGNORED);
            entry.setConfidenceNote("Marked as break slot by administrator.");
        } else if (entry.getDayOfWeek() == null || entry.getPeriodId() == null || entry.getSubjectId() == null
                || entry.getFacultyAssignmentId() == null || entry.getClassroomId() == null) {
            entry.setMatchStatus(ImportMatchStatus.MISSING_REQUIRED);
            entry.setConfidenceNote("Missing required schedule fields.");
        } else {
            entry.setMatchStatus(ImportMatchStatus.EXACT_MATCH);
            entry.setConfidenceNote("Verified by administrator");
        }
        entry.setUpdatedAt(now);
        entryRepository.save(entry);

        if (req.saveSubjectAlias() && entry.getRawSubjectText() != null && entry.getSubjectId() != null) {
            saveAliasIfAbsent(TimetableAliasType.SUBJECT, entry.getRawSubjectText(), entry.getSubjectId(),
                    subjectRepository.findById(entry.getSubjectId()).map(s -> s.getCode() + " - " + s.getName()).orElse("Subject"),
                    job.getDepartmentId(), adminIdentifier, now);
        }
        if (req.saveFacultyAlias() && entry.getRawFacultyText() != null && entry.getFacultyAssignmentId() != null) {
            assignmentRepository.findById(entry.getFacultyAssignmentId()).ifPresent(fa ->
                    saveAliasIfAbsent(TimetableAliasType.FACULTY, entry.getRawFacultyText(), fa.getTeacher().getId(),
                            fa.getTeacher().getFacultyId().value() + " - " + fa.getTeacher().getFirstName() + " " + fa.getTeacher().getLastName(),
                            job.getDepartmentId(), adminIdentifier, now));
        }

        List<TimetableImportEntryEntity> all = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        recomputeJobStatus(job, all, now);
        jobRepository.save(job);
        return getJobDetail(jobId);
    }

    @Transactional
    public ImportJobDetailDto addManualEntry(UUID jobId, UpdateImportEntryRequest req, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        List<TimetableImportEntryEntity> existing = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        Instant now = clock.instant();
        TimetableImportEntryEntity entry = new TimetableImportEntryEntity(
                UUID.randomUUID(), jobId, existing.size(), 1, ImportMatchStatus.MISSING_REQUIRED, now
        );
        entryRepository.save(entry);
        return updateEntry(jobId, entry.getId(), req, adminIdentifier);
    }

    @Transactional
    public ImportJobDetailDto deleteEntry(UUID jobId, UUID entryId) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        TimetableImportEntryEntity entry = entryRepository.findById(entryId)
                .filter(e -> e.getImportJobId().equals(jobId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import entry not found"));
        entryRepository.delete(entry);
        List<TimetableImportEntryEntity> all = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        recomputeJobStatus(job, all, clock.instant());
        jobRepository.save(job);
        return getJobDetail(jobId);
    }

    @Transactional
    public ImportJobDetailDto cancelJob(UUID jobId, String adminIdentifier) {
        TimetableImportJobEntity job = requireJob(jobId);
        if (job.getJobStatus() == ImportJobStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Published import jobs cannot be cancelled.");
        }
        Future<?> f = activeFutures.remove(jobId);
        if (f != null) f.cancel(true);
        job.setJobStatus(ImportJobStatus.CANCELLED);
        job.setUpdatedAt(clock.instant());
        fileService.deleteStoredFile(job.getTempStorageKey());
        job.setTempStorageKey(null);
        jobRepository.save(job);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_OCR_JOB_CANCELLED", "SUCCESS", job.getOriginalFilename());
        return getJobDetail(jobId);
    }

    @Transactional
    public ImportJobDetailDto retryJob(UUID jobId, String adminIdentifier) {
        TimetableImportJobEntity job = requireJob(jobId);
        if (job.getTempStorageKey() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source file is no longer available for retry.");
        }
        job.setJobStatus(ImportJobStatus.UPLOADED);
        job.setErrorCode(null);
        job.setErrorMessage(null);
        job.setProgressPercent(0);
        job.setUpdatedAt(clock.instant());
        jobRepository.save(job);
        Future<?> f = executor.submit(() -> processJobInternal(jobId));
        activeFutures.put(jobId, f);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_OCR_JOB_RETRIED", "SUCCESS", job.getOriginalFilename());
        return getJobDetail(jobId);
    }

    @Transactional
    public TimetableSummaryDto saveDraft(UUID jobId, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        TimetableSummaryDto draft = materializeDraft(job, adminIdentifier);
        job.setTimetableVersionId(draft.id());
        job.setUpdatedAt(clock.instant());
        jobRepository.save(job);
        return draft;
    }

    @Transactional
    public TimetableSummaryDto publishJob(UUID jobId, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        if (job.getJobStatus() == ImportJobStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This import job has already been published.");
        }
        List<TimetableImportEntryEntity> entries = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        List<TimetableImportEntryEntity> teachingEntries = entries.stream().filter(e -> !e.isBreakSlot()).toList();
        if (teachingEntries.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot publish an empty timetable import.");
        }
        boolean hasUnresolved = teachingEntries.stream().anyMatch(e ->
                e.getMatchStatus() == ImportMatchStatus.UNRECOGNIZED
                        || e.getMatchStatus() == ImportMatchStatus.MISSING_REQUIRED
                        || e.getMatchStatus() == ImportMatchStatus.CONFLICT);
        if (hasUnresolved) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resolve all unrecognized, missing, or conflicting entries before publishing.");
        }

        TimetableSummaryDto draft = job.getTimetableVersionId() != null
                ? managementService.getDetail(job.getTimetableVersionId()).summary()
                : materializeDraft(job, adminIdentifier);
        TimetableSummaryDto published = managementService.publish(draft.id(), adminIdentifier);

        job.setTimetableVersionId(published.id());
        job.setJobStatus(ImportJobStatus.PUBLISHED);
        job.setUpdatedAt(clock.instant());
        fileService.deleteStoredFile(job.getTempStorageKey());
        job.setTempStorageKey(null);
        jobRepository.save(job);
        auditService.record(adminIdentifier, published.id(), "TIMETABLE_OCR_PUBLISHED", "SUCCESS", "From job " + jobId);
        return published;
    }

    private TimetableSummaryDto materializeDraft(TimetableImportJobEntity job, String adminIdentifier) {
        if (job.getAcademicYearId() == null || job.getDepartmentId() == null
                || job.getSemesterId() == null || job.getSectionId() == null
                || job.getEffectiveFrom() == null || job.getEffectiveTo() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year, department, semester, section, and effective dates are required.");
        }
        TimetableSummaryDto draft = managementService.createDraft(new CreateTimetableRequest(
                job.getAcademicYearId(),
                job.getDepartmentId(),
                job.getSemesterId(),
                job.getSectionId(),
                job.getEffectiveFrom(),
                job.getEffectiveTo(),
                null
        ), adminIdentifier);

        List<PeriodConfigurationEntity> teachingPeriods = periodRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
                .filter(p -> p.getPeriodType() == PeriodType.TEACHING)
                .toList();
        List<TimetableImportEntryEntity> entries = entryRepository.findByImportJobIdOrderByRowIndexAsc(job.getId());

        for (TimetableImportEntryEntity entry : entries) {
            if (entry.isBreakSlot()) continue;
            if (entry.getDayOfWeek() == null || entry.getPeriodId() == null || entry.getSubjectId() == null
                    || entry.getFacultyAssignmentId() == null || entry.getClassroomId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Entry row " + (entry.getRowIndex() + 1) + " has missing required mappings.");
            }
            int span = Math.max(1, entry.getSpanPeriods());
            int startIdx = -1;
            for (int i = 0; i < teachingPeriods.size(); i++) {
                if (teachingPeriods.get(i).getId().equals(entry.getPeriodId())) {
                    startIdx = i;
                    break;
                }
            }
            if (startIdx == -1 || startIdx + span > teachingPeriods.size()) {
                managementService.addEntry(draft.id(), new UpsertEntryRequest(
                        entry.getDayOfWeek(), entry.getPeriodId(), entry.getSubjectId(),
                        entry.getFacultyAssignmentId(), entry.getClassroomId(),
                        entry.getClassType() != null ? entry.getClassType() : ClassType.LECTURE,
                        entry.getRawBatchText()
                ), adminIdentifier);
            } else {
                for (int offset = 0; offset < span; offset++) {
                    PeriodConfigurationEntity p = teachingPeriods.get(startIdx + offset);
                    managementService.addEntry(draft.id(), new UpsertEntryRequest(
                            entry.getDayOfWeek(), p.getId(), entry.getSubjectId(),
                            entry.getFacultyAssignmentId(), entry.getClassroomId(),
                            entry.getClassType() != null ? entry.getClassType() : ClassType.LECTURE,
                            entry.getRawBatchText()
                    ), adminIdentifier);
                }
            }
        }
        return managementService.getDetail(draft.id()).summary();
    }

    @Transactional(readOnly = true)
    public List<TimetableAliasDto> listAliases() {
        return aliasRepository.findByActiveTrueOrderByAliasTypeAscAliasTextAsc().stream()
                .map(a -> new TimetableAliasDto(a.getId(), a.getAliasType(), a.getAliasText(), a.getNormalizedAlias(),
                        a.getTargetId(), a.getTargetLabel(), a.getDepartmentId(), a.isActive()))
                .toList();
    }

    @Transactional
    public TimetableAliasDto createAlias(CreateTimetableAliasRequest req, String adminIdentifier) {
        Instant now = clock.instant();
        String norm = TimetableDatabaseMatcher.normalize(req.aliasText());
        if (norm.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Alias text cannot be blank.");
        }
        TimetableAliasEntity saved = aliasRepository.save(new TimetableAliasEntity(
                UUID.randomUUID(), req.aliasType(), req.aliasText().trim(), norm,
                req.targetId(), req.targetLabel().trim(), req.departmentId(), adminIdentifier, now
        ));
        return new TimetableAliasDto(saved.getId(), saved.getAliasType(), saved.getAliasText(), saved.getNormalizedAlias(),
                saved.getTargetId(), saved.getTargetLabel(), saved.getDepartmentId(), saved.isActive());
    }

    @Transactional
    public void deleteAlias(UUID aliasId) {
        TimetableAliasEntity alias = aliasRepository.findById(aliasId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alias not found"));
        alias.setActive(false);
        alias.setUpdatedAt(clock.instant());
        aliasRepository.save(alias);
    }

    @Scheduled(fixedDelay = 3600000)
    @Transactional
    public void cleanupExpiredJobs() {
        Instant now = clock.instant();
        List<TimetableImportJobEntity> expired = jobRepository.findByExpiresAtBeforeAndJobStatusNotIn(
                now, List.of(ImportJobStatus.EXPIRED, ImportJobStatus.PUBLISHED));
        for (TimetableImportJobEntity job : expired) {
            fileService.deleteStoredFile(job.getTempStorageKey());
            job.setTempStorageKey(null);
            job.setJobStatus(ImportJobStatus.EXPIRED);
            job.setUpdatedAt(now);
            jobRepository.save(job);
        }
    }

    private void recomputeJobStatus(TimetableImportJobEntity job, List<TimetableImportEntryEntity> entries, Instant now) {
        if (job.getJobStatus() == ImportJobStatus.PUBLISHED || job.getJobStatus() == ImportJobStatus.CANCELLED) {
            return;
        }
        Map<String, UUID> seenSlots = new HashMap<>();
        boolean anyNeedsReview = false;
        int teachingCount = 0;

        for (TimetableImportEntryEntity e : entries) {
            if (e.isBreakSlot()) continue;
            teachingCount++;
            List<String> errs = new ArrayList<>();
            if (e.getDayOfWeek() != null && e.getPeriodId() != null) {
                String slotKey = e.getDayOfWeek().name() + ":" + e.getPeriodId();
                if (seenSlots.containsKey(slotKey)) {
                    errs.add("Duplicate slot in this import (" + e.getDayOfWeek() + ")");
                    e.setMatchStatus(ImportMatchStatus.CONFLICT);
                } else {
                    seenSlots.put(slotKey, e.getId());
                }
            }
            if (e.getMatchStatus() == ImportMatchStatus.UNRECOGNIZED
                    || e.getMatchStatus() == ImportMatchStatus.MISSING_REQUIRED
                    || e.getMatchStatus() == ImportMatchStatus.SUGGESTED_MATCH
                    || e.getMatchStatus() == ImportMatchStatus.CONFLICT) {
                anyNeedsReview = true;
            }
            e.setValidationErrorsJson(errs.isEmpty() ? null : writeJson(errs));
            entryRepository.save(e);
        }

        boolean contextComplete = job.getAcademicYearId() != null && job.getDepartmentId() != null
                && job.getSemesterId() != null && job.getSectionId() != null
                && job.getEffectiveFrom() != null && job.getEffectiveTo() != null;

        if (!contextComplete || teachingCount == 0 || anyNeedsReview) {
            job.setJobStatus(ImportJobStatus.REVIEW_REQUIRED);
        } else {
            job.setJobStatus(ImportJobStatus.READY_TO_PUBLISH);
        }
        job.setUpdatedAt(now);
    }

    private void autoFillContextHints(TimetableImportJobEntity job, ExtractionOutput output) {
        var meta = output.metadata();
        if (job.getAcademicYearId() == null && meta.academicYearHint() != null) {
            yearRepository.findAll().stream()
                    .filter(y -> y.isActive() && y.getYearLabel().replaceAll("\\s+", "").contains(meta.academicYearHint().substring(0, 4)))
                    .findFirst()
                    .ifPresent(y -> {
                        job.setAcademicYearId(y.getId());
                        if (job.getEffectiveFrom() == null) job.setEffectiveFrom(y.getPeriod().getStartDate());
                        if (job.getEffectiveTo() == null) job.setEffectiveTo(y.getPeriod().getEndDate());
                    });
        }
        if (job.getDepartmentId() == null && meta.departmentHint() != null) {
            String normDept = TimetableDatabaseMatcher.normalize(meta.departmentHint());
            departmentRepository.findAll().stream()
                    .filter(d -> d.isActive() && (normDept.contains(TimetableDatabaseMatcher.normalize(d.getCode().value()))
                            || normDept.contains(TimetableDatabaseMatcher.normalize(d.getName()))))
                    .findFirst()
                    .ifPresent(d -> job.setDepartmentId(d.getId()));
        }
        if (job.getSemesterId() == null && meta.semesterHint() != null) {
            semesterRepository.findAll().stream()
                    .filter(s -> s.getSemesterNumber() == meta.semesterHint())
                    .findFirst()
                    .ifPresent(s -> job.setSemesterId(s.getId()));
        }
        if (job.getSectionId() == null && meta.sectionHint() != null && job.getDepartmentId() != null && job.getSemesterId() != null) {
            sectionRepository.findAll().stream()
                    .filter(sec -> sec.getDepartment().getId().equals(job.getDepartmentId())
                            && sec.getSemester().getId().equals(job.getSemesterId())
                            && sec.getSectionName().equalsIgnoreCase(meta.sectionHint()))
                    .findFirst()
                    .ifPresent(sec -> job.setSectionId(sec.getId()));
        }
    }

    private List<FacultyAssignmentEntity> loadScopedAssignments(TimetableImportJobEntity job) {
        if (job.getSectionId() != null) {
            return assignmentRepository.findBySectionIdAndActiveTrue(job.getSectionId()).stream()
                    .filter(a -> job.getAcademicYearId() == null || a.getAcademicYear().getId().equals(job.getAcademicYearId()))
                    .toList();
        }
        return assignmentRepository.findAll().stream().filter(FacultyAssignmentEntity::isActive).toList();
    }

    private void saveAliasIfAbsent(
            TimetableAliasType type,
            String rawAlias,
            UUID targetId,
            String targetLabel,
            UUID departmentId,
            String createdBy,
            Instant now
    ) {
        String norm = TimetableDatabaseMatcher.normalize(rawAlias);
        if (norm.isBlank()) return;
        boolean exists = departmentId != null
                ? aliasRepository.findByAliasTypeAndNormalizedAliasAndDepartmentIdAndActiveTrue(type, norm, departmentId).isPresent()
                : aliasRepository.findByAliasTypeAndNormalizedAliasAndDepartmentIdIsNullAndActiveTrue(type, norm).isPresent();
        if (!exists) {
            aliasRepository.save(new TimetableAliasEntity(
                    UUID.randomUUID(), type, rawAlias.trim(), norm, targetId, targetLabel, departmentId, createdBy, now
            ));
        }
    }

    private TimetableImportJobEntity requireJob(UUID jobId) {
        return jobRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable import job not found"));
    }

    private TimetableImportJobEntity requireEditableJob(UUID jobId) {
        TimetableImportJobEntity job = requireJob(jobId);
        if (job.getJobStatus() == ImportJobStatus.PUBLISHED
                || job.getJobStatus() == ImportJobStatus.CANCELLED
                || job.getJobStatus() == ImportJobStatus.EXPIRED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Import job is in terminal state: " + job.getJobStatus());
        }
        return job;
    }

    private ImportJobSummaryDto toSummary(TimetableImportJobEntity j) {
        return new ImportJobSummaryDto(
                j.getId(), j.getOriginalFilename(), j.getSourceFormat(), j.getFileSizeBytes(),
                j.getPageCount(), j.getSelectedPages(), j.getExtractionMethod(), j.getJobStatus(),
                j.getProgressPercent(), j.getExtractedInstitutionName(), j.getAcademicYearId(),
                j.getDepartmentId(), j.getSemesterId(), j.getSectionId(), j.getEffectiveFrom(),
                j.getEffectiveTo(), j.getTimetableVersionId(), j.getErrorCode(), j.getErrorMessage(),
                j.getCreatedBy(), j.getCreatedAt(), j.getExpiresAt()
        );
    }

    private ImportEntryDto toEntryDto(TimetableImportEntryEntity e) {
        return new ImportEntryDto(
                e.getId(), e.getRowIndex(), e.getPageNumber(), e.getRawDayText(), e.getRawPeriodText(),
                e.getRawTimeText(), e.getRawSubjectText(), e.getRawFacultyText(), e.getRawRoomText(),
                e.getRawClassTypeText(), e.getDayOfWeek(), e.getPeriodId(), e.getStartTime(), e.getEndTime(),
                e.getSubjectId(), e.getFacultyAssignmentId(), e.getClassroomId(), e.getClassType(),
                e.isBreakSlot(), e.getSpanPeriods(), e.getMatchStatus(), e.getConfidenceNote(),
                readStringList(e.getValidationErrorsJson()), e.isResolvedByAdmin()
        );
    }

    private String writeJson(List<String> list) {
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private List<String> readStringList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }
}
