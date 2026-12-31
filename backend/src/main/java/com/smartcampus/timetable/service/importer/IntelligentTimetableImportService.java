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
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.TimetableAliasType;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ActivityWithoutFacultyDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.BulkResolveAllRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.BulkResolveRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.CreateMissingAssignmentItem;
import com.smartcampus.timetable.dto.IntelligentImportDtos.CreateMissingAssignmentsRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.CreateTimetableAliasRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportEntryDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportJobDetailDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportJobSummaryDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportResolutionSummaryDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.MatchedTeacherCandidateDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.MissingAssignmentSuggestionDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.PeriodMismatchResolutionRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.SubjectTimingIssueDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.TimetableAliasDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UnresolvedItemDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UpdateImportContextRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UpdateImportEntryRequest;
import com.smartcampus.timetable.dto.TimetableDtos.CreateTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableConflictDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableSummaryDto;
import com.smartcampus.timetable.dto.TimetableDtos.UpsertEntryRequest;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableActivityPolicyEntity;
import com.smartcampus.timetable.persistence.entity.TimetableAliasEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableActivityPolicyJpaRepository;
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
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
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
    private final TeacherJpaRepository teacherRepository;
    private final ClassroomJpaRepository classroomRepository;
    private final PeriodConfigurationJpaRepository periodRepository;
    private final TimetableActivityPolicyJpaRepository activityPolicyRepository;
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
    private final long jobTimeoutSeconds;
    private final ExecutorService executor;
    private final ScheduledExecutorService timeoutWatchdog;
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
            TeacherJpaRepository teacherRepository,
            ClassroomJpaRepository classroomRepository,
            PeriodConfigurationJpaRepository periodRepository,
            TimetableActivityPolicyJpaRepository activityPolicyRepository,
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
            @Value("${smartcampus.timetable.import-jobs.worker-threads:2}") int workerThreads,
            @Value("${smartcampus.timetable.import-jobs.job-timeout-seconds:90}") long jobTimeoutSeconds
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
        this.teacherRepository = teacherRepository;
        this.classroomRepository = classroomRepository;
        this.periodRepository = periodRepository;
        this.activityPolicyRepository = activityPolicyRepository;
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
        this.jobTimeoutSeconds = Math.max(10, jobTimeoutSeconds);
        this.executor = Executors.newFixedThreadPool(Math.max(1, Math.min(workerThreads, 4)));
        this.timeoutWatchdog = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "timetable-ocr-watchdog");
            t.setDaemon(true);
            return t;
        });
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
        timeoutWatchdog.shutdownNow();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverInterruptedJobsOnStartup() {
        List<TimetableImportJobEntity> pending = jobRepository.findByJobStatusIn(
                List.of(ImportJobStatus.UPLOADED, ImportJobStatus.PROCESSING));
        Instant now = clock.instant();
        for (TimetableImportJobEntity job : pending) {
            if (job.getJobStatus() == ImportJobStatus.PROCESSING) {
                job.setJobStatus(ImportJobStatus.FAILED);
                job.setProgressPercent(100);
                job.setErrorCode("EXTRACTION_INTERRUPTED");
                job.setErrorMessage("OCR processing was interrupted by a server restart. Click Retry to run extraction again.");
                job.setUpdatedAt(now);
                jobRepository.save(job);
            } else if (job.getJobStatus() == ImportJobStatus.UPLOADED && job.getTempStorageKey() != null) {
                submitWorker(job.getId(), 0, null);
            }
        }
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
        if (effectiveFrom != null || effectiveTo != null) {
            if (academicYearId != null) {
                AcademicYearEntity year = yearRepository.findById(academicYearId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year not found."));
                com.smartcampus.timetable.service.TimetableManagementService
                        .validateDatesWithinAcademicPeriod(effectiveFrom, effectiveTo, year);
            } else if (effectiveFrom != null && effectiveTo != null && effectiveTo.isBefore(effectiveFrom)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "effectiveTo (" + effectiveTo + ") must be on or after effectiveFrom (" + effectiveFrom + ").");
            }
        }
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
            submitWorker(jobId, 0, null);
        }
        return txTemplate.execute(status -> getJobDetail(jobId));
    }

    public ImportJobDetailDto reprocessJob(
            UUID jobId,
            int rotationDegrees,
            TimetableDocumentExtractor.CropRegion crop,
            String adminIdentifier
    ) {
        txTemplate.executeWithoutResult(status -> {
            TimetableImportJobEntity job = requireEditableJob(jobId);
            if (job.getTempStorageKey() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source file is no longer available for reprocessing.");
            }
            job.setJobStatus(ImportJobStatus.UPLOADED);
            job.setExtractionMethod(null);
            job.setErrorCode(null);
            job.setErrorMessage(null);
            job.setProgressPercent(0);
            job.setUpdatedAt(clock.instant());
            jobRepository.save(job);
        });
        submitWorker(jobId, rotationDegrees, crop);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_OCR_JOB_REPROCESSED", "SUCCESS", "rot=" + rotationDegrees);
        return txTemplate.execute(status -> getJobDetail(jobId));
    }

    private void submitWorker(UUID jobId, int rotationDegrees, TimetableDocumentExtractor.CropRegion crop) {
        Future<?> existing = activeFutures.remove(jobId);
        if (existing != null) {
            existing.cancel(true);
        }
        Future<?> f = executor.submit(() -> processJobInternal(jobId, rotationDegrees, crop));
        activeFutures.put(jobId, f);
        timeoutWatchdog.schedule(() -> handleTimeoutIfStillActive(jobId, f), jobTimeoutSeconds, TimeUnit.SECONDS);
    }

    private void handleTimeoutIfStillActive(UUID jobId, Future<?> expectedFuture) {
        if (activeFutures.get(jobId) != expectedFuture || expectedFuture.isDone()) {
            return;
        }
        log.warn("Timetable import job {} exceeded {}s timeout; cancelling worker.", jobId, jobTimeoutSeconds);
        activeFutures.remove(jobId, expectedFuture);
        expectedFuture.cancel(true);
        txTemplate.executeWithoutResult(status -> jobRepository.findById(jobId).ifPresent(j -> {
            if (j.getJobStatus() == ImportJobStatus.UPLOADED || j.getJobStatus() == ImportJobStatus.PROCESSING) {
                j.setJobStatus(ImportJobStatus.FAILED);
                j.setProgressPercent(100);
                j.setErrorCode("EXTRACTION_TIMEOUT");
                j.setErrorMessage("OCR processing exceeded the " + jobTimeoutSeconds + "s time limit. Try cropping tightly around the timetable grid or retrying.");
                j.setUpdatedAt(clock.instant());
                jobRepository.save(j);
            }
        }));
    }

    public void processJobInternal(UUID jobId) {
        processJobInternal(jobId, 0, null);
    }

    public void processJobInternal(UUID jobId, int rotationDegrees, TimetableDocumentExtractor.CropRegion crop) {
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

            AtomicInteger lastPct = new AtomicInteger(15);
            AtomicReference<String> lastMethod = new AtomicReference<>(job.getExtractionMethod());
            TimetableDocumentExtractor.ImportProgressCallback progressCb = new TimetableDocumentExtractor.ImportProgressCallback() {
                @Override
                public void onProgress(int percent, String extractionMethod) {
                    int clamped = Math.max(15, Math.min(89, percent));
                    boolean methodChanged = extractionMethod != null && !extractionMethod.equals(lastMethod.get());
                    if (clamped >= lastPct.get() + 5 || methodChanged) {
                        lastPct.set(Math.max(lastPct.get(), clamped));
                        if (extractionMethod != null) {
                            lastMethod.set(extractionMethod);
                        }
                        txTemplate.executeWithoutResult(st -> jobRepository.findById(jobId).ifPresent(j -> {
                            if (j.getJobStatus() == ImportJobStatus.PROCESSING) {
                                j.setProgressPercent(lastPct.get());
                                if (extractionMethod != null) {
                                    j.setExtractionMethod(extractionMethod);
                                }
                                j.setUpdatedAt(clock.instant());
                                jobRepository.save(j);
                            }
                        }));
                    }
                }

                @Override
                public boolean isCancelled() {
                    return Thread.currentThread().isInterrupted();
                }
            };

            byte[] bytes = fileService.readStoredBytes(job.getTempStorageKey());
            ExtractionOutput output = extractor.extract(
                    job.getSourceFormat(), bytes, job.getSelectedPages(), rotationDegrees, crop, progressCb);

            txTemplate.executeWithoutResult(st -> jobRepository.findById(jobId).ifPresent(j -> {
                if (j.getJobStatus() == ImportJobStatus.PROCESSING) {
                    j.setProgressPercent(90);
                    j.setExtractionMethod(output.extractionMethod());
                    j.setUpdatedAt(clock.instant());
                    jobRepository.save(j);
                }
            }));

            txTemplate.executeWithoutResult(status -> {
                TimetableImportJobEntity j = jobRepository.findById(jobId).orElseThrow();
                if (j.getJobStatus() == ImportJobStatus.CANCELLED || j.getJobStatus() == ImportJobStatus.FAILED) {
                    return;
                }
                Instant now = clock.instant();
                j.setPageCount(output.totalPages());
                j.setExtractionMethod(output.extractionMethod());
                j.setExtractedInstitutionName(output.metadata().institutionName());
                j.setWarningsJson(writeJson(output.warnings()));
                j.setProgressPercent(95);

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
                    entry.setRawSubjectText(TimetableTextParser.looksLikeTimeRange(slot.rawSubjectText()) ? "" : slot.rawSubjectText());
                    entry.setRawFacultyText(slot.rawFacultyText());
                    entry.setRawRoomText(slot.rawRoomText());
                    entry.setRawClassTypeText(slot.rawClassTypeText());
                    entry.setRawBatchText(slot.rawBatchText());
                    entry.setDayOfWeek(slot.parsedDay());
                    entry.setStartTime(slot.parsedStartTime());
                    entry.setEndTime(slot.parsedEndTime());
                    entry.setBreakSlot(slot.breakSlot());
                    entry.setSpanPeriods(slot.spanPeriods());
                    entry.setClassType(slot.breakSlot() ? null : TimetableDatabaseMatcher.parseClassType(slot.rawClassTypeText(), slot.rawSubjectText(), slot.spanPeriods()));

                    Map<ClassType, TimetableActivityPolicyEntity> policies = loadPolicyMap();
                    matcher.matchEntry(entry, j.getDepartmentId(), subjects, assignments, classrooms, periods, policies, now);
                    savedEntries.add(entryRepository.save(entry));
                }

                recomputeJobStatus(j, savedEntries, now);
                j.setProgressPercent(100);
                jobRepository.save(j);
            });
        } catch (Throwable ex) {
            log.warn("Timetable import job {} failed: {}", jobId, ex.getMessage());
            txTemplate.executeWithoutResult(status -> {
                jobRepository.findById(jobId).ifPresent(j -> {
                    if (j.getJobStatus() == ImportJobStatus.CANCELLED || j.getJobStatus() == ImportJobStatus.FAILED) {
                        return;
                    }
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
        List<TimetableImportEntryEntity> rawEntries = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        List<ImportEntryDto> entries = rawEntries.stream().map(this::toEntryDto).toList();
        List<FacultyAssignmentEntity> assignments = loadScopedAssignments(job);
        List<PeriodConfigurationEntity> periods = periodRepository.findByActiveTrueOrderByDisplayOrderAsc();
        Map<ClassType, TimetableActivityPolicyEntity> policies = loadPolicyMap();
        return new ImportJobDetailDto(
                toSummary(job),
                readStringList(job.getWarningsJson()),
                entries,
                ocrEngine.isAvailable(),
                buildResolutionSummary(job, rawEntries, assignments, periods, policies)
        );
    }

    @Transactional
    public ImportJobDetailDto revalidateJob(UUID jobId, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        Instant now = clock.instant();
        revalidateEntriesInternal(job, now);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_OCR_JOB_REVALIDATED", "SUCCESS", "Entries=" + entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId).size());
        return getJobDetail(jobId);
    }

    private void revalidateEntriesInternal(TimetableImportJobEntity job, Instant now) {
        List<SubjectEntity> subjects = subjectRepository.findAll();
        List<FacultyAssignmentEntity> assignments = loadScopedAssignments(job);
        List<ClassroomEntity> classrooms = classroomRepository.findAll();
        List<PeriodConfigurationEntity> periods = periodRepository.findByActiveTrueOrderByDisplayOrderAsc();
        Map<ClassType, TimetableActivityPolicyEntity> policies = loadPolicyMap();

        List<TimetableImportEntryEntity> entries = entryRepository.findByImportJobIdOrderByRowIndexAsc(job.getId());
        for (TimetableImportEntryEntity entry : entries) {
            if (!entry.isResolvedByAdmin()) {
                if (entry.getSubjectId() == null && entry.getClassroomId() == null
                        && entry.getFacultyAssignmentId() == null && !entry.isFacultyExemptConfirmed()) {
                    matcher.matchEntry(entry, job.getDepartmentId(), subjects, assignments, classrooms, periods, policies, now);
                } else {
                    recomputeAdminPartiallyResolvedEntry(entry, job, subjects, assignments, classrooms, periods, policies, now);
                }
                entryRepository.save(entry);
            }
        }
        recomputeJobStatus(job, entries, now);
        jobRepository.save(job);
    }

    private void recomputeAdminPartiallyResolvedEntry(
            TimetableImportEntryEntity entry,
            TimetableImportJobEntity job,
            List<SubjectEntity> subjects,
            List<FacultyAssignmentEntity> assignments,
            List<ClassroomEntity> classrooms,
            List<PeriodConfigurationEntity> periods,
            Map<ClassType, TimetableActivityPolicyEntity> policies,
            Instant now
    ) {
        if (entry.isBreakSlot()) {
            entry.setMatchStatus(ImportMatchStatus.BREAK_IGNORED);
            entry.setUpdatedAt(now);
            return;
        }
        // Preserve any admin-assigned IDs while auto-matching still-blank fields
        UUID savedSubject = entry.getSubjectId();
        UUID savedRoom = entry.getClassroomId();
        UUID savedPeriod = entry.getPeriodId();
        UUID savedFaculty = entry.getFacultyAssignmentId();
        String savedExtraFaculty = entry.getAdditionalFacultyAssignmentIdsJson();

        matcher.matchEntry(entry, job.getDepartmentId(), subjects, assignments, classrooms, periods, policies, now);

        // Preserve admin-assigned IDs only if they remain compatible with the entry's subject, section, and academic year
        if (savedSubject != null) entry.setSubjectId(savedSubject);
        if (savedRoom != null) entry.setClassroomId(savedRoom);
        if (savedPeriod != null) entry.setPeriodId(savedPeriod);
        Map<UUID, FacultyAssignmentEntity> assignMapForRestore = new HashMap<>();
        for (FacultyAssignmentEntity fa : assignments) assignMapForRestore.put(fa.getId(), fa);
        List<UUID> validRestored = new ArrayList<>();
        java.util.Set<UUID> seenTeacherRestore = new java.util.LinkedHashSet<>();
        if (savedFaculty != null) {
            FacultyAssignmentEntity fa = assignMapForRestore.get(savedFaculty);
            if (TimetableDatabaseMatcher.isAssignmentCompatible(fa, entry.getSubjectId(), job.getSectionId(), job.getAcademicYearId())
                    && seenTeacherRestore.add(fa.getTeacher().getId())) {
                validRestored.add(fa.getId());
            }
        }
        for (UUID extraId : TimetableDatabaseMatcher.readUuidList(savedExtraFaculty)) {
            FacultyAssignmentEntity fa = assignMapForRestore.get(extraId);
            if (TimetableDatabaseMatcher.isAssignmentCompatible(fa, entry.getSubjectId(), job.getSectionId(), job.getAcademicYearId())
                    && seenTeacherRestore.add(fa.getTeacher().getId())) {
                validRestored.add(fa.getId());
            }
        }
        if (!validRestored.isEmpty()) {
            entry.setFacultyAssignmentId(validRestored.get(0));
            entry.setAdditionalFacultyAssignmentIdsJson(
                    validRestored.size() > 1
                            ? TimetableDatabaseMatcher.writeUuidList(validRestored.subList(1, validRestored.size()))
                            : null
            );
        }

        List<PeriodConfigurationEntity> teachingPeriods = periods.stream()
                .filter(p -> p.isActive() && p.getPeriodType() == PeriodType.TEACHING).toList();
        boolean timingIssue = false;
        String timingNote = null;
        if (entry.getPeriodId() != null && !entry.isPeriodTimingConfirmed()
                && entry.getStartTime() != null && entry.getEndTime() != null) {
            PeriodConfigurationEntity cfg = teachingPeriods.stream()
                    .filter(p -> p.getId().equals(entry.getPeriodId())).findFirst().orElse(null);
            if (cfg != null) {
                TimetableDatabaseMatcher.PeriodTimingEvaluation eval = TimetableDatabaseMatcher.evaluatePeriodTiming(
                        cfg, entry.getStartTime(), entry.getEndTime(), Math.max(1, entry.getSpanPeriods()), teachingPeriods);
                timingIssue = eval.timingMismatch() || eval.multiPeriodSpanIncomplete();
                timingNote = eval.note();
            }
        }

        ClassType ct = entry.getClassType() != null
                ? entry.getClassType()
                : TimetableDatabaseMatcher.parseClassType(entry.getRawClassTypeText(), entry.getRawSubjectText(), entry.getSpanPeriods());
        boolean exemptOk = entry.isFacultyExemptConfirmed() && TimetableDatabaseMatcher.isNoFacultyPermitted(ct, policies);
        boolean facultyOk;
        if (exemptOk) {
            facultyOk = true;
        } else {
            List<String> tokens = TimetableTextParser.splitFacultyTokens(entry.getRawFacultyText());
            List<UUID> assignedIds = new ArrayList<>();
            if (entry.getFacultyAssignmentId() != null) assignedIds.add(entry.getFacultyAssignmentId());
            assignedIds.addAll(TimetableDatabaseMatcher.readUuidList(entry.getAdditionalFacultyAssignmentIdsJson()));
            Map<UUID, FacultyAssignmentEntity> assignById = new HashMap<>();
            for (FacultyAssignmentEntity fa : assignments) assignById.put(fa.getId(), fa);
            facultyOk = !assignedIds.isEmpty() && (tokens.isEmpty() || tokens.stream().allMatch(tok ->
                    assignedIds.stream().map(assignById::get).filter(java.util.Objects::nonNull)
                            .anyMatch(a -> matcher.tokenMatchesAssignment(tok, job.getDepartmentId(), a))));
        }

        if (entry.getDayOfWeek() != null && entry.getPeriodId() != null && entry.getSubjectId() != null
                && entry.getClassroomId() != null && facultyOk) {
            if (timingIssue) {
                entry.setMatchStatus(ImportMatchStatus.SUGGESTED_MATCH);
                if (timingNote != null) {
                    entry.setConfidenceNote(timingNote.length() > 250 ? timingNote.substring(0, 250) : timingNote);
                }
            } else {
                entry.setMatchStatus(ImportMatchStatus.EXACT_MATCH);
                entry.setConfidenceNote(exemptOk ? "Activity without faculty (confirmed by policy)" : "Matched after academic resolution");
            }
        } else {
            entry.setMatchStatus(entry.getSubjectId() == null ? ImportMatchStatus.UNRECOGNIZED : ImportMatchStatus.MISSING_REQUIRED);
        }
        entry.setUpdatedAt(now);
    }

    @Transactional
    public ImportJobDetailDto bulkResolve(UUID jobId, BulkResolveRequest req, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        Instant now = clock.instant();
        int updatedCount = applySingleBulkResolve(job, req, adminIdentifier, now);
        revalidateEntriesInternal(job, now);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_OCR_BULK_RESOLVED", "SUCCESS",
                req.category() + ":" + req.rawValue() + " (" + updatedCount + " entries)");
        return getJobDetail(jobId);
    }

    @Transactional
    public ImportJobDetailDto resolvePeriodMismatch(UUID jobId, PeriodMismatchResolutionRequest req, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        Instant now = clock.instant();
        applyPeriodMismatchResolution(job, req, adminIdentifier, now);
        revalidateEntriesInternal(job, now);
        return getJobDetail(jobId);
    }

    @Transactional
    public ImportJobDetailDto bulkResolveAll(UUID jobId, BulkResolveAllRequest req, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        Instant now = clock.instant();
        int totalOps = 0;
        if (req.resolutions() != null) {
            for (BulkResolveRequest r : req.resolutions()) {
                totalOps += applySingleBulkResolve(job, r, adminIdentifier, now);
            }
        }
        if (req.periodResolutions() != null) {
            for (PeriodMismatchResolutionRequest pr : req.periodResolutions()) {
                applyPeriodMismatchResolution(job, pr, adminIdentifier, now);
                totalOps++;
            }
        }
        if (req.confirmNoFacultyEntryIds() != null && !req.confirmNoFacultyEntryIds().isEmpty()) {
            Map<ClassType, TimetableActivityPolicyEntity> policies = loadPolicyMap();
            for (UUID entryId : req.confirmNoFacultyEntryIds()) {
                TimetableImportEntryEntity entry = entryRepository.findById(entryId)
                        .filter(e -> e.getImportJobId().equals(jobId))
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import entry not found: " + entryId));
                ClassType ct = entry.getClassType() != null
                        ? entry.getClassType()
                        : TimetableDatabaseMatcher.parseClassType(entry.getRawClassTypeText(), entry.getRawSubjectText(), entry.getSpanPeriods());
                if (!TimetableDatabaseMatcher.isNoFacultyPermitted(ct, policies)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Institutional policy requires a faculty member for " + ct + " (row " + (entry.getRowIndex() + 1) + ").");
                }
                entry.setClassType(ct);
                entry.setFacultyAssignmentId(null);
                entry.setAdditionalFacultyAssignmentIdsJson(null);
                entry.setFacultyExemptConfirmed(true);
                entry.setFacultyExemptConfirmedBy(adminIdentifier);
                entry.setUpdatedAt(now);
                entryRepository.save(entry);
                totalOps++;
            }
        }
        revalidateEntriesInternal(job, now);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_OCR_BULK_RESOLVED_ALL", "SUCCESS",
                "Applied " + totalOps + " updates without re-running OCR");
        return getJobDetail(jobId);
    }

    @Transactional
    public ImportJobDetailDto createMissingAssignments(
            UUID jobId,
            CreateMissingAssignmentsRequest req,
            String adminIdentifier
    ) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        if (job.getAcademicYearId() == null || job.getDepartmentId() == null
                || job.getSemesterId() == null || job.getSectionId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Select Academic Year, Department, Semester, and Section before creating faculty-subject assignments.");
        }
        AcademicYearEntity year = yearRepository.findById(job.getAcademicYearId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year not found."));
        DepartmentEntity dept = departmentRepository.findById(job.getDepartmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department not found."));
        SectionEntity section = sectionRepository.findById(job.getSectionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Section not found."));
        if (!section.getDepartment().getId().equals(dept.getId())
                || !section.getSemester().getId().equals(job.getSemesterId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Selected section does not belong to the chosen department and semester.");
        }

        Instant now = clock.instant();
        LocalDate effFrom = job.getEffectiveFrom() != null ? job.getEffectiveFrom()
                : (year.getPeriod() != null ? year.getPeriod().getStartDate() : LocalDate.now(clock));
        LocalDate effTo = job.getEffectiveTo() != null ? job.getEffectiveTo()
                : (year.getPeriod() != null ? year.getPeriod().getEndDate() : null);

        int createdCount = 0;
        int reusedCount = 0;
        for (CreateMissingAssignmentItem item : req.items()) {
            TeacherEntity teacher = teacherRepository.findById(item.teacherId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected faculty member not found."));
            if (teacher.getTeacherStatus() != com.smartcampus.common.domain.TeacherStatus.ACTIVE) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Faculty " + teacher.getFacultyId().value() + " is not ACTIVE and cannot be assigned.");
            }
            SubjectEntity subject = subjectRepository.findById(item.subjectId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected subject not found."));
            if (!subject.isActive()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Subject " + subject.getCode().value() + " is inactive and cannot be assigned.");
            }

            var existingOpt = assignmentRepository.findByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId(
                    teacher.getId(), subject.getId(), section.getId(), year.getId());
            if (existingOpt.isPresent()) {
                reusedCount++;
            } else {
                FacultyAssignmentEntity created = assignmentRepository.save(new FacultyAssignmentEntity(
                        UUID.randomUUID(), teacher, subject, dept, section, year, effFrom, effTo, true
                ));
                auditService.record(adminIdentifier, created.getId(), "FACULTY_ASSIGNMENT_CREATED", "SUCCESS",
                        teacher.getFacultyId().value() + " -> " + subject.getCode().value() + " (" + dept.getCode().value() + " Sec " + section.getSectionName() + ")");
                createdCount++;
            }

            if (item.saveAlias() && item.facultyToken() != null && !item.facultyToken().isBlank()
                    && !TimetableTextParser.isPlaceholderFacultyLabel(item.facultyToken())) {
                String tokenLabel = item.facultyToken().trim();
                saveAliasIfAbsent(
                        TimetableAliasType.FACULTY,
                        TimetableDatabaseMatcher.stripHonorific(tokenLabel),
                        teacher.getId(),
                        teacher.getFacultyId().value() + " - " + teacher.getFirstName() + " " + teacher.getLastName(),
                        dept.getId(),
                        adminIdentifier,
                        now
                );
            }
        }

        // Immediately map matching entries and revalidate without repeating OCR
        revalidateEntriesInternal(job, now);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_OCR_ASSIGNMENTS_RESOLVED", "SUCCESS",
                "created=" + createdCount + ", reused=" + reusedCount);
        return getJobDetail(jobId);
    }

    private void applyPeriodMismatchResolution(
            TimetableImportJobEntity job,
            PeriodMismatchResolutionRequest req,
            String adminIdentifier,
            Instant now
    ) {
        String action = req.action().trim().toUpperCase(java.util.Locale.ROOT);
        PeriodConfigurationEntity existing = periodRepository.findById(req.periodId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Period not found"));
        List<TimetableImportEntryEntity> entries = entryRepository.findByImportJobIdOrderByRowIndexAsc(job.getId());
        List<UUID> targetIds = req.affectedEntryIds() != null && !req.affectedEntryIds().isEmpty()
                ? req.affectedEntryIds()
                : entries.stream().filter(e -> req.periodId().equals(e.getPeriodId())).map(TimetableImportEntryEntity::getId).toList();

        switch (action) {
            case "UPDATE_PERIOD" -> {
                if (req.newStartTime() == null || req.newEndTime() == null || !req.newEndTime().isAfter(req.newStartTime())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid newStartTime and newEndTime are required.");
                }
                long existingMins = Duration.between(existing.getStartTime(), existing.getEndTime()).toMinutes();
                long proposedMins = Duration.between(req.newStartTime(), req.newEndTime()).toMinutes();
                boolean targetsMultiPeriod = entries.stream()
                        .anyMatch(e -> targetIds.contains(e.getId()) && e.getSpanPeriods() > 1);
                boolean looksLikeMultiPeriodBlock = existingMins > 0
                        && proposedMins >= 95
                        && proposedMins >= Math.round(existingMins * 1.6);
                if (looksLikeMultiPeriodBlock || (targetsMultiPeriod && proposedMins > Math.max(existingMins, 65) * 1.4)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Cannot extend single period " + existing.getLabel() + " to cover a multi-period block ("
                                    + req.newStartTime() + "-" + req.newEndTime()
                                    + "). Configure subsequent period(s) (e.g. P" + (existing.getPeriodNumber() + 1) + ") instead.");
                }
                for (PeriodConfigurationEntity other : periodRepository.findByActiveTrueOrderByDisplayOrderAsc()) {
                    if (other.getId().equals(existing.getId())) continue;
                    if (conflictService.intervalsOverlap(req.newStartTime(), req.newEndTime(), other.getStartTime(), other.getEndTime())) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                "Updated timing overlaps with existing period " + other.getLabel()
                                        + " (" + other.getStartTime() + "-" + other.getEndTime() + ").");
                    }
                }
                existing.update(existing.getLabel(), req.newStartTime(), req.newEndTime(),
                        existing.getPeriodType(), existing.getDisplayOrder(), existing.isActive());
                periodRepository.save(existing);
                auditService.record(adminIdentifier, existing.getId(), "PERIOD_TIMING_UPDATED", "SUCCESS",
                        existing.getLabel() + " -> " + req.newStartTime() + "-" + req.newEndTime());
            }
            case "KEEP_CONFIGURED" -> {
                for (TimetableImportEntryEntity e : entries) {
                    if (targetIds.contains(e.getId())) {
                        e.setPeriodTimingConfirmed(true);
                        e.setUpdatedAt(now);
                        entryRepository.save(e);
                    }
                }
                auditService.record(adminIdentifier, job.getId(), "TIMETABLE_PERIOD_TIMING_CONFIRMED", "SUCCESS",
                        existing.getLabel() + " kept configured timing for " + targetIds.size() + " entry(s)");
            }
            case "MAP_TO_PERIOD" -> {
                if (req.targetPeriodId() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetPeriodId is required for MAP_TO_PERIOD.");
                }
                PeriodConfigurationEntity targetPeriod = periodRepository.findById(req.targetPeriodId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target period not found."));
                List<PeriodConfigurationEntity> teachingPeriods = periodRepository.findByActiveTrueOrderByDisplayOrderAsc()
                        .stream().filter(p -> p.getPeriodType() == PeriodType.TEACHING).toList();
                for (TimetableImportEntryEntity e : entries) {
                    if (targetIds.contains(e.getId())) {
                        e.setPeriodId(targetPeriod.getId());
                        e.setStartTime(targetPeriod.getStartTime());
                        e.setEndTime(TimetableDatabaseMatcher.computeSpanEndTime(targetPeriod, Math.max(1, e.getSpanPeriods()), teachingPeriods));
                        e.setPeriodTimingConfirmed(true);
                        e.setUpdatedAt(now);
                        entryRepository.save(e);
                    }
                }
                auditService.record(adminIdentifier, job.getId(), "TIMETABLE_PERIOD_REMAPPED", "SUCCESS",
                        "Mapped " + targetIds.size() + " entry(s) to " + targetPeriod.getLabel());
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported period mismatch action: " + action);
        }
    }

    private int applySingleBulkResolve(
            TimetableImportJobEntity job,
            BulkResolveRequest req,
            String adminIdentifier,
            Instant now
    ) {
        String category = req.category().trim().toUpperCase(java.util.Locale.ROOT);
        String normRaw = TimetableDatabaseMatcher.normalize(req.rawValue());
        if (normRaw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Raw value to match cannot be blank.");
        }

        List<TimetableImportEntryEntity> entries = entryRepository.findByImportJobIdOrderByRowIndexAsc(job.getId());
        List<SubjectEntity> subjects = subjectRepository.findAll();
        List<FacultyAssignmentEntity> assignments = loadScopedAssignments(job);
        List<ClassroomEntity> classrooms = classroomRepository.findAll();
        List<PeriodConfigurationEntity> periods = periodRepository.findByActiveTrueOrderByDisplayOrderAsc();
        List<PeriodConfigurationEntity> teachingPeriods = periods.stream()
                .filter(p -> p.getPeriodType() == PeriodType.TEACHING).toList();
        Map<ClassType, TimetableActivityPolicyEntity> policies = loadPolicyMap();

        if ("FACULTY_EXEMPT".equals(category)) {
            if (!Boolean.TRUE.equals(req.confirmNoFaculty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Explicit administrator confirmation is required to allow an activity without faculty.");
            }
            int count = 0;
            for (TimetableImportEntryEntity entry : entries) {
                if (entry.isBreakSlot()) continue;
                String subjNorm = TimetableDatabaseMatcher.normalize(entry.getRawSubjectText());
                if (!subjNorm.equals(normRaw)) continue;
                ClassType ct = entry.getClassType() != null
                        ? entry.getClassType()
                        : TimetableDatabaseMatcher.parseClassType(entry.getRawClassTypeText(), entry.getRawSubjectText(), entry.getSpanPeriods());
                if (!TimetableDatabaseMatcher.isNoFacultyPermitted(ct, policies)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Institutional policy does not allow " + ct + " without faculty.");
                }
                entry.setClassType(ct);
                entry.setFacultyAssignmentId(null);
                entry.setAdditionalFacultyAssignmentIdsJson(null);
                entry.setFacultyExemptConfirmed(true);
                entry.setFacultyExemptConfirmedBy(adminIdentifier);
                entry.setUpdatedAt(now);
                entryRepository.save(entry);
                count++;
            }
            return count;
        }

        if (req.targetId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetId is required for category " + category);
        }

        switch (category) {
            case "SUBJECT" -> {
                SubjectEntity subject = subjectRepository.findById(req.targetId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected subject not found."));
                if (TimetableTextParser.looksLikeTimeRange(subject.getName())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subject name cannot be a period timing.");
                }
                if (req.saveAlias()) {
                    saveAliasIfAbsent(TimetableAliasType.SUBJECT, req.rawValue(), subject.getId(),
                            subject.getCode().value() + " - " + subject.getName(), job.getDepartmentId(), adminIdentifier, now);
                }
            }
            case "FACULTY" -> {
                FacultyAssignmentEntity assignment = assignmentRepository.findById(req.targetId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected faculty assignment not found."));
                if (req.saveAlias() && !TimetableTextParser.isPlaceholderFacultyLabel(req.rawValue())) {
                    saveAliasIfAbsent(TimetableAliasType.FACULTY, req.rawValue(), assignment.getTeacher().getId(),
                            assignment.getTeacher().getFacultyId().value() + " - "
                                    + assignment.getTeacher().getFirstName() + " " + assignment.getTeacher().getLastName(),
                            job.getDepartmentId(), adminIdentifier, now);
                }
            }
            case "CLASSROOM" -> {
                ClassroomEntity room = classroomRepository.findById(req.targetId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected classroom not found."));
                if (req.saveAlias()) {
                    saveAliasIfAbsent(TimetableAliasType.CLASSROOM, req.rawValue(), room.getId(),
                            room.getRoomCode() + " - " + room.getRoomName(), job.getDepartmentId(), adminIdentifier, now);
                }
            }
            case "PERIOD" -> periodRepository.findById(req.targetId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected period not found."));
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported resolution category: " + category);
        }

        FacultyAssignmentEntity bulkFacultyAssignment = "FACULTY".equals(category)
                ? assignmentRepository.findById(req.targetId()).orElse(null)
                : null;
        int updatedCount = 0;
        for (TimetableImportEntryEntity entry : entries) {
            if (entry.isBreakSlot()) continue;
            boolean matches = switch (category) {
                case "SUBJECT" -> entry.getRawSubjectText() != null
                        && TimetableDatabaseMatcher.normalize(entry.getRawSubjectText()).equals(normRaw);
                case "FACULTY" -> TimetableTextParser.splitFacultyTokens(entry.getRawFacultyText()).stream()
                        .anyMatch(t -> TimetableDatabaseMatcher.normalize(t).equals(normRaw))
                        && (req.secondaryTargetId() == null || req.secondaryTargetId().equals(entry.getSubjectId()))
                        && (bulkFacultyAssignment == null
                            || TimetableDatabaseMatcher.isAssignmentCompatible(
                                    bulkFacultyAssignment, entry.getSubjectId(), job.getSectionId(), job.getAcademicYearId()));
                case "CLASSROOM" -> entry.getRawRoomText() != null
                        && TimetableDatabaseMatcher.normalize(entry.getRawRoomText()).equals(normRaw);
                case "PERIOD" -> entry.getRawPeriodText() != null
                        && TimetableDatabaseMatcher.normalize(entry.getRawPeriodText()).equals(normRaw);
                default -> false;
            };
            if (!matches) continue;

            switch (category) {
                case "SUBJECT" -> {
                    if (!java.util.Objects.equals(entry.getSubjectId(), req.targetId())) {
                        entry.setFacultyAssignmentId(null);
                        entry.setAdditionalFacultyAssignmentIdsJson(null);
                    }
                    entry.setSubjectId(req.targetId());
                }
                case "FACULTY" -> {
                    java.util.LinkedHashSet<UUID> allAssigned = new java.util.LinkedHashSet<>();
                    java.util.LinkedHashSet<UUID> seenTeachers = new java.util.LinkedHashSet<>();
                    List<UUID> candidateIds = new ArrayList<>();
                    if (entry.getFacultyAssignmentId() != null) candidateIds.add(entry.getFacultyAssignmentId());
                    candidateIds.addAll(TimetableDatabaseMatcher.readUuidList(entry.getAdditionalFacultyAssignmentIdsJson()));
                    candidateIds.add(req.targetId());
                    for (FacultyAssignmentEntity fa : assignmentRepository.findAllById(candidateIds)) {
                        if (TimetableDatabaseMatcher.isAssignmentCompatible(fa, entry.getSubjectId(), job.getSectionId(), job.getAcademicYearId())
                                && seenTeachers.add(fa.getTeacher().getId())) {
                            allAssigned.add(fa.getId());
                        }
                    }
                    List<UUID> idList = new ArrayList<>(allAssigned);
                    entry.setFacultyAssignmentId(idList.isEmpty() ? null : idList.get(0));
                    entry.setAdditionalFacultyAssignmentIdsJson(
                            idList.size() > 1 ? TimetableDatabaseMatcher.writeUuidList(idList.subList(1, idList.size())) : null);
                    entry.setFacultyExemptConfirmed(false);
                    entry.setFacultyExemptConfirmedBy(null);
                }
                case "CLASSROOM" -> entry.setClassroomId(req.targetId());
                case "PERIOD" -> {
                    entry.setPeriodId(req.targetId());
                    entry.setPeriodTimingConfirmed(true);
                    periodRepository.findById(req.targetId()).ifPresent(p -> {
                        entry.setStartTime(p.getStartTime());
                        entry.setEndTime(TimetableDatabaseMatcher.computeSpanEndTime(p, Math.max(1, entry.getSpanPeriods()), teachingPeriods));
                    });
                }
            }
            if (!entry.isResolvedByAdmin()) {
                recomputeAdminPartiallyResolvedEntry(entry, job, subjects, assignments, classrooms, periods, policies, now);
            }
            entry.setUpdatedAt(now);
            entryRepository.save(entry);
            updatedCount++;
        }
        return updatedCount;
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
        return updateContext(jobId, req, "SYSTEM");
    }

    @Transactional
    public ImportJobDetailDto updateContext(UUID jobId, UpdateImportContextRequest req, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        if (req.academicYearId() != null) {
            AcademicYearEntity year = yearRepository.findById(req.academicYearId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year not found."));
            if (req.effectiveFrom() != null || req.effectiveTo() != null) {
                com.smartcampus.timetable.service.TimetableManagementService
                        .validateDatesWithinAcademicPeriod(req.effectiveFrom(), req.effectiveTo(), year);
            }
        } else if (req.effectiveFrom() != null && req.effectiveTo() != null
                && req.effectiveTo().isBefore(req.effectiveFrom())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "effectiveTo (" + req.effectiveTo() + ") must be on or after effectiveFrom (" + req.effectiveFrom() + ").");
        }
        LocalDate oldFrom = job.getEffectiveFrom();
        LocalDate oldTo = job.getEffectiveTo();
        job.setAcademicYearId(req.academicYearId());
        job.setDepartmentId(req.departmentId());
        job.setSemesterId(req.semesterId());
        job.setSectionId(req.sectionId());
        job.setEffectiveFrom(req.effectiveFrom());
        job.setEffectiveTo(req.effectiveTo());

        Instant now = clock.instant();
        revalidateEntriesInternal(job, now);
        if (!java.util.Objects.equals(oldFrom, req.effectiveFrom())
                || !java.util.Objects.equals(oldTo, req.effectiveTo())) {
            auditService.record(
                    adminIdentifier,
                    jobId,
                    "TIMETABLE_OCR_DATES_UPDATED",
                    "SUCCESS",
                    String.format("%s..%s -> %s..%s (no OCR rerun)", oldFrom, oldTo, req.effectiveFrom(), req.effectiveTo())
            );
        }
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
        if (req.spanPeriods() != null) entry.setSpanPeriods(req.spanPeriods());
        if (req.breakSlot() != null) entry.setBreakSlot(req.breakSlot());
        entry.setClassType(req.classType() != null ? req.classType() : ClassType.LECTURE);
        if (Boolean.TRUE.equals(req.confirmPeriodTiming())) {
            entry.setPeriodTimingConfirmed(true);
        }

        List<PeriodConfigurationEntity> teachingPeriods = periodRepository.findByActiveTrueOrderByDisplayOrderAsc()
                .stream().filter(p -> p.getPeriodType() == PeriodType.TEACHING).toList();
        if (req.periodId() != null) {
            periodRepository.findById(req.periodId()).ifPresent(p -> {
                entry.setStartTime(p.getStartTime());
                entry.setEndTime(TimetableDatabaseMatcher.computeSpanEndTime(p, Math.max(1, entry.getSpanPeriods()), teachingPeriods));
            });
        }
        entry.setSubjectId(req.subjectId());
        entry.setFacultyAssignmentId(req.facultyAssignmentId());
        entry.setAdditionalFacultyAssignmentIdsJson(TimetableDatabaseMatcher.writeUuidList(req.additionalFacultyAssignmentIds()));
        entry.setClassroomId(req.classroomId());

        Map<ClassType, TimetableActivityPolicyEntity> policies = loadPolicyMap();
        boolean facultyExempt = false;
        if (req.facultyAssignmentId() == null && Boolean.TRUE.equals(req.confirmNoFaculty())) {
            if (!TimetableDatabaseMatcher.isNoFacultyPermitted(entry.getClassType(), policies)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Institutional policy requires an assigned faculty member for " + entry.getClassType() + ".");
            }
            entry.setFacultyExemptConfirmed(true);
            entry.setFacultyExemptConfirmedBy(adminIdentifier);
            facultyExempt = true;
        } else {
            entry.setFacultyExemptConfirmed(false);
            entry.setFacultyExemptConfirmedBy(null);
        }
        entry.setResolvedByAdmin(true);

        boolean facultyOk = facultyExempt || entry.getFacultyAssignmentId() != null;
        if (entry.isBreakSlot()) {
            entry.setMatchStatus(ImportMatchStatus.BREAK_IGNORED);
            entry.setConfidenceNote("Marked as break slot by administrator.");
        } else if (entry.getDayOfWeek() == null || entry.getPeriodId() == null || entry.getSubjectId() == null
                || !facultyOk || entry.getClassroomId() == null) {
            entry.setMatchStatus(ImportMatchStatus.MISSING_REQUIRED);
            entry.setConfidenceNote("Missing required schedule fields.");
        } else {
            entry.setMatchStatus(ImportMatchStatus.EXACT_MATCH);
            entry.setConfidenceNote(facultyExempt ? "Activity without faculty (confirmed by administrator)" : "Verified by administrator");
        }
        entry.setUpdatedAt(now);
        entryRepository.save(entry);

        if (req.saveSubjectAlias() && entry.getRawSubjectText() != null && entry.getSubjectId() != null) {
            saveAliasIfAbsent(TimetableAliasType.SUBJECT, entry.getRawSubjectText(), entry.getSubjectId(),
                    subjectRepository.findById(entry.getSubjectId()).map(s -> s.getCode() + " - " + s.getName()).orElse("Subject"),
                    job.getDepartmentId(), adminIdentifier, now);
        }
        if (req.saveFacultyAlias() && entry.getRawFacultyText() != null && entry.getFacultyAssignmentId() != null
                && !TimetableTextParser.isPlaceholderFacultyLabel(entry.getRawFacultyText())) {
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
    public void discardJob(UUID jobId, String adminIdentifier) {
        TimetableImportJobEntity job = requireJob(jobId);
        if (job.getJobStatus() == ImportJobStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Published import jobs cannot be discarded. Archive the published timetable instead.");
        }
        if (job.getTimetableVersionId() != null) {
            var linkedStatus = managementService.findVersionStatus(job.getTimetableVersionId());
            if (linkedStatus.isPresent() && linkedStatus.get() != com.smartcampus.timetable.domain.TimetableStatus.DRAFT) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cannot discard an import job linked to a published or archived timetable.");
            }
        }
        Future<?> f = activeFutures.remove(jobId);
        if (f != null) f.cancel(true);
        String storageKey = job.getTempStorageKey();
        String auditDetails = job.getOriginalFilename() + " (" + job.getJobStatus() + ")";
        entryRepository.deleteByImportJobId(jobId);
        jobRepository.delete(job);
        fileService.deleteStoredFile(storageKey);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_IMPORT_JOB_DISCARDED", "SUCCESS", auditDetails);
    }

    public ImportJobDetailDto retryJob(UUID jobId, String adminIdentifier) {
        txTemplate.executeWithoutResult(status -> {
            TimetableImportJobEntity job = requireJob(jobId);
            if (job.getTempStorageKey() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source file is no longer available for retry.");
            }
            job.setJobStatus(ImportJobStatus.UPLOADED);
            job.setExtractionMethod(null);
            job.setErrorCode(null);
            job.setErrorMessage(null);
            job.setProgressPercent(0);
            job.setUpdatedAt(clock.instant());
            jobRepository.save(job);
        });
        submitWorker(jobId, 0, null);
        auditService.record(adminIdentifier, jobId, "TIMETABLE_OCR_JOB_RETRIED", "SUCCESS", jobId.toString());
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
                        || e.getMatchStatus() == ImportMatchStatus.SUGGESTED_MATCH
                        || e.getMatchStatus() == ImportMatchStatus.CONFLICT);
        if (hasUnresolved) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resolve all unrecognized, missing, or conflicting entries before publishing.");
        }

        // Block publication if any referenced subject still has a period timing as its subject name
        java.util.Set<UUID> usedSubjectIds = teachingEntries.stream()
                .map(TimetableImportEntryEntity::getSubjectId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        if (!usedSubjectIds.isEmpty()) {
            List<String> badSubjects = subjectRepository.findAllById(usedSubjectIds).stream()
                    .filter(s -> TimetableTextParser.looksLikeTimeRange(s.getName()))
                    .map(s -> s.getCode().value() + " (" + s.getName() + ")")
                    .toList();
            if (!badSubjects.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Correct subject names that contain period timings before publishing: " + String.join(", ", badSubjects));
            }
        }

        if (job.getAcademicYearId() != null) {
            AcademicYearEntity year = yearRepository.findById(job.getAcademicYearId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year not found."));
            com.smartcampus.timetable.service.TimetableManagementService
                    .validateDatesWithinAcademicPeriod(job.getEffectiveFrom(), job.getEffectiveTo(), year);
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
            boolean facultyOk = entry.getFacultyAssignmentId() != null || entry.isFacultyExemptConfirmed();
            if (entry.getDayOfWeek() == null || entry.getPeriodId() == null || entry.getSubjectId() == null
                    || !facultyOk || entry.getClassroomId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Entry row " + (entry.getRowIndex() + 1) + " has missing required mappings.");
            }
            List<UUID> extraFacultyIds = TimetableDatabaseMatcher.readUuidList(entry.getAdditionalFacultyAssignmentIdsJson());
            ClassType ctype = entry.getClassType() != null
                    ? entry.getClassType()
                    : TimetableDatabaseMatcher.parseClassType(entry.getRawClassTypeText(), entry.getRawSubjectText(), entry.getSpanPeriods());
            int span = Math.max(1, entry.getSpanPeriods());
            int startIdx = -1;
            for (int i = 0; i < teachingPeriods.size(); i++) {
                if (teachingPeriods.get(i).getId().equals(entry.getPeriodId())) {
                    startIdx = i;
                    break;
                }
            }
            UUID spanGroupId = span >= 2 ? UUID.randomUUID() : null;
            if (startIdx == -1 || startIdx + span > teachingPeriods.size()) {
                managementService.addEntry(draft.id(), new UpsertEntryRequest(
                        entry.getDayOfWeek(), entry.getPeriodId(), entry.getSubjectId(),
                        entry.getFacultyAssignmentId(), extraFacultyIds, entry.getClassroomId(),
                        ctype, entry.getRawBatchText(), entry.isFacultyExemptConfirmed(),
                        spanGroupId, entry.getStartTime(), entry.getEndTime()
                ), adminIdentifier);
            } else {
                java.time.LocalTime blockStart = teachingPeriods.get(startIdx).getStartTime();
                java.time.LocalTime blockEnd = teachingPeriods.get(startIdx + span - 1).getEndTime();
                for (int offset = 0; offset < span; offset++) {
                    PeriodConfigurationEntity p = teachingPeriods.get(startIdx + offset);
                    managementService.addEntry(draft.id(), new UpsertEntryRequest(
                            entry.getDayOfWeek(), p.getId(), entry.getSubjectId(),
                            entry.getFacultyAssignmentId(), extraFacultyIds, entry.getClassroomId(),
                            ctype, entry.getRawBatchText(), entry.isFacultyExemptConfirmed(),
                            spanGroupId, blockStart, blockEnd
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
        if (req.aliasType() == TimetableAliasType.FACULTY && TimetableTextParser.isPlaceholderFacultyLabel(req.aliasText())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Placeholder faculty labels cannot be saved as aliases.");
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

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void recoverStalledJobs() {
        Instant cutoff = clock.instant().minusSeconds(jobTimeoutSeconds + 30);
        List<TimetableImportJobEntity> active = jobRepository.findByJobStatusIn(
                List.of(ImportJobStatus.PROCESSING, ImportJobStatus.UPLOADED));
        for (TimetableImportJobEntity job : active) {
            if (job.getUpdatedAt() != null && job.getUpdatedAt().isBefore(cutoff) && !activeFutures.containsKey(job.getId())) {
                job.setJobStatus(ImportJobStatus.FAILED);
                job.setProgressPercent(100);
                job.setErrorCode("EXTRACTION_STALLED");
                job.setErrorMessage("OCR job stalled without active worker progress. Click Retry to run extraction again.");
                job.setUpdatedAt(clock.instant());
                jobRepository.save(job);
            }
        }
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

        AcademicYearEntity jobYear = job.getAcademicYearId() != null
                ? yearRepository.findById(job.getAcademicYearId()).orElse(null)
                : null;
        SectionEntity jobSection = job.getSectionId() != null
                ? sectionRepository.findById(job.getSectionId()).orElse(null)
                : null;
        String expectedYearLabel = jobYear != null ? jobYear.getYearLabel() : null;
        String expectedSectionLabel = jobSection != null
                ? jobSection.getDepartment().getCode().value()
                    + " Sem " + jobSection.getSemester().getSemesterNumber()
                    + " Sec " + jobSection.getSectionName()
                : null;

        java.util.Set<UUID> allSubjIds = new java.util.HashSet<>();
        java.util.Set<UUID> allPeriodIds = new java.util.HashSet<>();
        java.util.Set<UUID> allAssignIds = new java.util.HashSet<>();
        for (TimetableImportEntryEntity e : entries) {
            if (e.isBreakSlot()) continue;
            if (e.getSubjectId() != null) allSubjIds.add(e.getSubjectId());
            if (e.getPeriodId() != null) allPeriodIds.add(e.getPeriodId());
            if (e.getFacultyAssignmentId() != null) allAssignIds.add(e.getFacultyAssignmentId());
            allAssignIds.addAll(TimetableDatabaseMatcher.readUuidList(e.getAdditionalFacultyAssignmentIdsJson()));
        }
        Map<UUID, SubjectEntity> subjById = new HashMap<>();
        if (!allSubjIds.isEmpty()) {
            for (SubjectEntity s : subjectRepository.findAllById(allSubjIds)) subjById.put(s.getId(), s);
        }
        Map<UUID, PeriodConfigurationEntity> periodById = new HashMap<>();
        if (!allPeriodIds.isEmpty()) {
            for (PeriodConfigurationEntity p : periodRepository.findAllById(allPeriodIds)) periodById.put(p.getId(), p);
        }
        Map<UUID, FacultyAssignmentEntity> assignById = new HashMap<>();
        if (!allAssignIds.isEmpty()) {
            for (FacultyAssignmentEntity fa : assignmentRepository.findAllById(allAssignIds)) assignById.put(fa.getId(), fa);
        }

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

            if (!e.isFacultyExemptConfirmed()) {
                List<UUID> linkedAssignIds = new ArrayList<>();
                if (e.getFacultyAssignmentId() != null) linkedAssignIds.add(e.getFacultyAssignmentId());
                linkedAssignIds.addAll(TimetableDatabaseMatcher.readUuidList(e.getAdditionalFacultyAssignmentIdsJson()));
                if (!linkedAssignIds.isEmpty()) {
                    PeriodConfigurationEntity per = e.getPeriodId() != null ? periodById.get(e.getPeriodId()) : null;
                    SubjectEntity sub = e.getSubjectId() != null ? subjById.get(e.getSubjectId()) : null;
                    String pLabel = per != null ? ("P" + per.getPeriodNumber()) : (e.getRawPeriodText() != null ? e.getRawPeriodText() : "?");
                    String subCode = sub != null ? sub.getCode().value() : (e.getRawSubjectText() != null ? e.getRawSubjectText() : "?");
                    String slotLabel = (e.getDayOfWeek() != null ? e.getDayOfWeek().name() : "?") + " " + pLabel + " (" + subCode + ")";
                    java.util.Set<UUID> seenTeachers = new java.util.HashSet<>();
                    for (UUID faId : linkedAssignIds) {
                        FacultyAssignmentEntity fa = assignById.get(faId);
                        errs.addAll(TimetableDatabaseMatcher.validateFacultyAssignmentForContext(
                                fa, e.getSubjectId(), subCode,
                                job.getSectionId(), expectedSectionLabel,
                                job.getAcademicYearId(), expectedYearLabel,
                                job.getEffectiveFrom(), job.getEffectiveTo(),
                                slotLabel
                        ));
                        if (fa != null && !seenTeachers.add(fa.getTeacher().getId())) {
                            errs.add(slotLabel + ": Faculty " + fa.getTeacher().getFacultyId().value()
                                    + " is assigned more than once on the same slot.");
                        }
                    }
                    if (!errs.isEmpty()) {
                        e.setMatchStatus(ImportMatchStatus.CONFLICT);
                    }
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
        boolean datesValid = contextComplete && !job.getEffectiveTo().isBefore(job.getEffectiveFrom());
        if (datesValid && jobYear != null && jobYear.getPeriod() != null) {
            datesValid = !job.getEffectiveFrom().isBefore(jobYear.getPeriod().getStartDate())
                    && !job.getEffectiveTo().isAfter(jobYear.getPeriod().getEndDate());
        }

        if (!contextComplete || !datesValid || teachingCount == 0 || anyNeedsReview) {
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
        if (type == TimetableAliasType.FACULTY && TimetableTextParser.isPlaceholderFacultyLabel(rawAlias)) return;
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

    private Map<ClassType, TimetableActivityPolicyEntity> loadPolicyMap() {
        Map<ClassType, TimetableActivityPolicyEntity> map = new java.util.EnumMap<>(ClassType.class);
        for (TimetableActivityPolicyEntity p : activityPolicyRepository.findAll()) {
            map.put(p.getClassType(), p);
        }
        return map;
    }

    private ImportResolutionSummaryDto buildResolutionSummary(
            TimetableImportJobEntity job,
            List<TimetableImportEntryEntity> entries,
            List<FacultyAssignmentEntity> assignments,
            List<PeriodConfigurationEntity> periods,
            Map<ClassType, TimetableActivityPolicyEntity> policies
    ) {
        int resolved = 0;
        int uncertain = 0;
        int missing = 0;
        int conflict = 0;
        int brk = 0;

        List<PeriodConfigurationEntity> teachingPeriods = periods.stream()
                .filter(p -> p.isActive() && p.getPeriodType() == PeriodType.TEACHING)
                .toList();
        Map<UUID, PeriodConfigurationEntity> periodById = new HashMap<>();
        for (PeriodConfigurationEntity p : teachingPeriods) periodById.put(p.getId(), p);
        Map<UUID, FacultyAssignmentEntity> assignById = new HashMap<>();
        for (FacultyAssignmentEntity fa : assignments) assignById.put(fa.getId(), fa);

        Map<String, List<TimetableImportEntryEntity>> subjGroups = new java.util.LinkedHashMap<>();
        Map<String, List<TimetableImportEntryEntity>> facGroups = new java.util.LinkedHashMap<>();
        Map<String, String> facRawLabel = new HashMap<>();
        Map<String, List<TimetableImportEntryEntity>> activityNoFacGroups = new java.util.LinkedHashMap<>();
        Map<String, ClassType> activityNoFacType = new HashMap<>();
        Map<String, String> activityNoFacLabel = new HashMap<>();
        Map<String, UUID> activityNoFacSubjectId = new HashMap<>();
        Map<String, List<TimetableImportEntryEntity>> roomGroups = new java.util.LinkedHashMap<>();
        Map<String, List<TimetableImportEntryEntity>> periodGroups = new java.util.LinkedHashMap<>();
        Map<String, List<TimetableImportEntryEntity>> mismatchGroups = new java.util.LinkedHashMap<>();
        Map<String, PeriodConfigurationEntity> mismatchPeriod = new HashMap<>();
        Map<String, java.time.LocalTime[]> mismatchDocTimes = new HashMap<>();

        for (TimetableImportEntryEntity e : entries) {
            switch (e.getMatchStatus()) {
                case EXACT_MATCH -> resolved++;
                case SUGGESTED_MATCH -> uncertain++;
                case CONFLICT -> conflict++;
                case BREAK_IGNORED -> brk++;
                case UNRECOGNIZED, MISSING_REQUIRED -> missing++;
            }
            if (e.isBreakSlot()) continue;

            if (e.getSubjectId() == null) {
                String raw = e.getRawSubjectText() != null && !e.getRawSubjectText().isBlank()
                        && !TimetableTextParser.looksLikeTimeRange(e.getRawSubjectText())
                        ? e.getRawSubjectText().trim() : "(Missing Subject)";
                subjGroups.computeIfAbsent("SUBJ:" + TimetableDatabaseMatcher.normalize(raw), k -> new ArrayList<>()).add(e);
            }

            // Individual "+"-separated faculty resolution (never combined as one faculty account!)
            // Entries with NO faculty listed are kept SEPARATE from missingFaculty so placeholders
            // like "(Missing Faculty)" or "No faculty listed" are NEVER treated as faculty names.
            ClassType ct = e.getClassType() != null
                    ? e.getClassType()
                    : TimetableDatabaseMatcher.parseClassType(e.getRawClassTypeText(), e.getRawSubjectText(), e.getSpanPeriods());
            boolean policyAllowsNoFac = TimetableDatabaseMatcher.isNoFacultyPermitted(ct, policies);
            boolean confirmedNoFac = e.isFacultyExemptConfirmed() && policyAllowsNoFac;
            List<String> tokens = TimetableTextParser.splitFacultyTokens(e.getRawFacultyText());
            if (tokens.isEmpty()) {
                if (!confirmedNoFac && e.getFacultyAssignmentId() == null) {
                    String subjHint = e.getRawSubjectText() != null && !e.getRawSubjectText().isBlank()
                            && !TimetableTextParser.looksLikeTimeRange(e.getRawSubjectText())
                            ? e.getRawSubjectText().trim() : ct.name().replace('_', ' ');
                    String key = ct.name() + "::" + TimetableDatabaseMatcher.normalize(subjHint);
                    activityNoFacGroups.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
                    activityNoFacType.putIfAbsent(key, ct);
                    activityNoFacLabel.putIfAbsent(key, subjHint);
                    if (e.getSubjectId() != null) {
                        activityNoFacSubjectId.putIfAbsent(key, e.getSubjectId());
                    }
                }
            } else {
                List<UUID> assignedIds = new ArrayList<>();
                if (e.getFacultyAssignmentId() != null) assignedIds.add(e.getFacultyAssignmentId());
                assignedIds.addAll(TimetableDatabaseMatcher.readUuidList(e.getAdditionalFacultyAssignmentIdsJson()));

                for (String token : tokens) {
                    if (TimetableTextParser.isPlaceholderFacultyLabel(token)) continue;
                    boolean matched = assignedIds.stream()
                            .map(assignById::get)
                            .filter(java.util.Objects::nonNull)
                            .anyMatch(a -> matcher.tokenMatchesAssignment(token, job.getDepartmentId(), a));
                    if (!matched) {
                        String key = "FAC:" + TimetableDatabaseMatcher.normalize(token);
                        facGroups.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
                        facRawLabel.putIfAbsent(key, token);
                    }
                }
            }

            if (e.getClassroomId() == null) {
                String raw = e.getRawRoomText() != null && !e.getRawRoomText().isBlank()
                        ? e.getRawRoomText().trim() : "(Missing Classroom)";
                roomGroups.computeIfAbsent("ROOM:" + TimetableDatabaseMatcher.normalize(raw), k -> new ArrayList<>()).add(e);
            }
            if (e.getPeriodId() == null) {
                String raw = e.getRawPeriodText() != null && !e.getRawPeriodText().isBlank()
                        ? e.getRawPeriodText().trim() : "(Missing Period)";
                periodGroups.computeIfAbsent("PER:" + TimetableDatabaseMatcher.normalize(raw), k -> new ArrayList<>()).add(e);
            } else if (!e.isPeriodTimingConfirmed() && e.getStartTime() != null && e.getEndTime() != null) {
                PeriodConfigurationEntity cfg = periodById.get(e.getPeriodId());
                if (cfg != null) {
                    TimetableDatabaseMatcher.PeriodTimingEvaluation eval = TimetableDatabaseMatcher.evaluatePeriodTiming(
                            cfg, e.getStartTime(), e.getEndTime(), Math.max(1, e.getSpanPeriods()), teachingPeriods);
                    // Only emit a PeriodTimingMismatchDto when NOT an incomplete/multi-period block lacking subsequent period config
                    if (eval.timingMismatch() && !eval.multiPeriodSpanIncomplete()) {
                        String mKey = cfg.getId() + ":" + e.getStartTime() + "-" + e.getEndTime();
                        mismatchGroups.computeIfAbsent(mKey, k -> new ArrayList<>()).add(e);
                        mismatchPeriod.putIfAbsent(mKey, cfg);
                        mismatchDocTimes.putIfAbsent(mKey, new java.time.LocalTime[]{e.getStartTime(), e.getEndTime()});
                    }
                }
            }
        }

        List<UnresolvedItemDto> missingFaculty = new ArrayList<>();
        for (Map.Entry<String, List<TimetableImportEntryEntity>> ge : facGroups.entrySet()) {
            String label = facRawLabel.get(ge.getKey());
            if (label == null || TimetableTextParser.isPlaceholderFacultyLabel(label)) continue;
            List<TimetableImportEntryEntity> group = ge.getValue();
            TimetableImportEntryEntity first = group.get(0);
            missingFaculty.add(new UnresolvedItemDto(
                    "FACULTY",
                    label,
                    first.getRawSubjectText(),
                    null,
                    null,
                    group.size(),
                    group.stream().map(TimetableImportEntryEntity::getId).toList()
            ));
        }

        List<ActivityWithoutFacultyDto> activitiesWithoutFaculty = new ArrayList<>();
        for (Map.Entry<String, List<TimetableImportEntryEntity>> ae : activityNoFacGroups.entrySet()) {
            String key = ae.getKey();
            ClassType ct = activityNoFacType.get(key);
            TimetableActivityPolicyEntity pol = policies.get(ct);
            boolean allowWithout = TimetableDatabaseMatcher.isNoFacultyPermitted(ct, policies);
            boolean reqConfirm = pol == null || pol.isRequiresAdminConfirmation();
            String desc = pol != null ? pol.getDescription()
                    : (allowWithout ? "May omit faculty with administrator confirmation." : "Faculty assignment required.");
            List<TimetableImportEntryEntity> group = ae.getValue();
            activitiesWithoutFaculty.add(new ActivityWithoutFacultyDto(
                    ct,
                    activityNoFacLabel.get(key),
                    activityNoFacSubjectId.get(key),
                    allowWithout,
                    reqConfirm,
                    desc,
                    group.size(),
                    group.stream().map(TimetableImportEntryEntity::getId).toList()
            ));
        }

        List<com.smartcampus.timetable.dto.IntelligentImportDtos.PeriodTimingMismatchDto> mismatches = new ArrayList<>();
        for (Map.Entry<String, List<TimetableImportEntryEntity>> me : mismatchGroups.entrySet()) {
            PeriodConfigurationEntity cfg = mismatchPeriod.get(me.getKey());
            java.time.LocalTime[] docTimes = mismatchDocTimes.get(me.getKey());
            mismatches.add(new com.smartcampus.timetable.dto.IntelligentImportDtos.PeriodTimingMismatchDto(
                    cfg.getId(),
                    cfg.getPeriodNumber(),
                    cfg.getLabel(),
                    cfg.getStartTime(),
                    cfg.getEndTime(),
                    docTimes[0],
                    docTimes[1],
                    me.getValue().size(),
                    me.getValue().stream().map(TimetableImportEntryEntity::getId).toList()
            ));
        }

        // Build streamlined missing faculty-subject assignment suggestions using existing teachers
        List<TeacherEntity> allTeachers = teacherRepository.findAll().stream()
                .filter(t -> t.getTeacherStatus() == com.smartcampus.common.domain.TeacherStatus.ACTIVE)
                .toList();
        List<SubjectEntity> allSubjects = subjectRepository.findAll();
        Map<UUID, SubjectEntity> subjectById = new HashMap<>();
        Map<String, SubjectEntity> subjectByNormCode = new HashMap<>();
        for (SubjectEntity s : allSubjects) {
            subjectById.put(s.getId(), s);
            subjectByNormCode.put(TimetableDatabaseMatcher.normalize(s.getCode().value()), s);
        }

        // Flag any subject referenced by this job whose subject_name is a period timing (e.g. 09:00-09:55)
        Map<UUID, SubjectTimingIssueDto> timingIssuesMap = new java.util.LinkedHashMap<>();
        for (TimetableImportEntryEntity e : entries) {
            if (e.isBreakSlot()) continue;
            SubjectEntity sub = e.getSubjectId() != null ? subjectById.get(e.getSubjectId()) : null;
            if (sub == null && e.getRawSubjectText() != null) {
                sub = subjectByNormCode.get(TimetableDatabaseMatcher.normalize(e.getRawSubjectText()));
            }
            if (sub != null && TimetableTextParser.looksLikeTimeRange(sub.getName())) {
                timingIssuesMap.putIfAbsent(sub.getId(),
                        new SubjectTimingIssueDto(sub.getId(), sub.getCode().value(), sub.getName()));
            }
        }

        Map<String, List<TimetableImportEntryEntity>> assignSugGroups = new java.util.LinkedHashMap<>();
        Map<String, String> assignSugToken = new HashMap<>();
        Map<String, SubjectEntity> assignSugSubject = new HashMap<>();
        for (TimetableImportEntryEntity e : entries) {
            if (e.isBreakSlot()) continue;
            SubjectEntity sub = e.getSubjectId() != null ? subjectById.get(e.getSubjectId()) : null;
            if (sub == null && e.getRawSubjectText() != null) {
                sub = subjectByNormCode.get(TimetableDatabaseMatcher.normalize(e.getRawSubjectText()));
            }
            if (sub == null) continue;
            List<String> tokens = TimetableTextParser.splitFacultyTokens(e.getRawFacultyText());
            if (tokens.isEmpty()) continue;

            List<UUID> assignedIds = new ArrayList<>();
            if (e.getFacultyAssignmentId() != null) assignedIds.add(e.getFacultyAssignmentId());
            assignedIds.addAll(TimetableDatabaseMatcher.readUuidList(e.getAdditionalFacultyAssignmentIdsJson()));

            for (String token : tokens) {
                boolean alreadyLinked = assignedIds.stream()
                        .map(assignById::get)
                        .filter(java.util.Objects::nonNull)
                        .anyMatch(a -> matcher.tokenMatchesAssignment(token, job.getDepartmentId(), a));
                if (!alreadyLinked) {
                    String key = TimetableDatabaseMatcher.normalize(TimetableDatabaseMatcher.stripHonorific(token))
                            + "::" + sub.getId();
                    assignSugGroups.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
                    assignSugToken.putIfAbsent(key, token);
                    assignSugSubject.putIfAbsent(key, sub);
                }
            }
        }

        List<MissingAssignmentSuggestionDto> missingAssignments = new ArrayList<>();
        for (Map.Entry<String, List<TimetableImportEntryEntity>> ae : assignSugGroups.entrySet()) {
            String key = ae.getKey();
            String token = assignSugToken.get(key);
            SubjectEntity sub = assignSugSubject.get(key);
            List<TimetableImportEntryEntity> group = ae.getValue();
            List<MatchedTeacherCandidateDto> candidates = matcher.findExistingTeacherCandidates(
                    token, job.getDepartmentId(), sub.getId(), allTeachers, assignments);

            MatchedTeacherCandidateDto best = candidates.size() == 1
                    && ("EXACT_ID".equals(candidates.get(0).matchType())
                        || "ALIAS".equals(candidates.get(0).matchType())
                        || "EXACT_NAME".equals(candidates.get(0).matchType())
                        || "UNIQUE_INITIALS".equals(candidates.get(0).matchType()))
                    ? candidates.get(0)
                    : null;
            boolean ready = best != null && !best.alreadyAssignedToSubject();

            missingAssignments.add(new MissingAssignmentSuggestionDto(
                    token,
                    best != null ? best.teacherId() : null,
                    best != null ? best.facultyId() : null,
                    best != null ? best.fullName() : null,
                    best != null ? best.matchType() : (candidates.isEmpty() ? "NOT_FOUND" : "AMBIGUOUS"),
                    sub.getId(),
                    sub.getCode().value(),
                    sub.getName(),
                    group.size(),
                    group.stream().map(TimetableImportEntryEntity::getId).toList(),
                    candidates,
                    ready
            ));
        }

        return new ImportResolutionSummaryDto(
                resolved,
                uncertain,
                missing,
                conflict,
                brk,
                toUnresolvedItems("SUBJECT", subjGroups),
                missingFaculty,
                toUnresolvedItems("CLASSROOM", roomGroups),
                toUnresolvedItems("PERIOD", periodGroups),
                mismatches,
                missingAssignments,
                new ArrayList<>(timingIssuesMap.values()),
                activitiesWithoutFaculty
        );
    }

    private List<UnresolvedItemDto> toUnresolvedItems(String category, Map<String, List<TimetableImportEntryEntity>> groups) {
        List<UnresolvedItemDto> items = new ArrayList<>();
        for (List<TimetableImportEntryEntity> group : groups.values()) {
            TimetableImportEntryEntity first = group.get(0);
            String raw = switch (category) {
                case "SUBJECT" -> first.getRawSubjectText() != null && !first.getRawSubjectText().isBlank()
                        && !TimetableTextParser.looksLikeTimeRange(first.getRawSubjectText())
                        ? first.getRawSubjectText().trim() : "(Missing Subject)";
                case "FACULTY" -> first.getRawFacultyText() != null && !first.getRawFacultyText().isBlank()
                        ? first.getRawFacultyText().trim() : "(Missing Faculty)";
                case "CLASSROOM" -> first.getRawRoomText() != null && !first.getRawRoomText().isBlank()
                        ? first.getRawRoomText().trim() : "(Missing Classroom)";
                case "PERIOD" -> first.getRawPeriodText() != null && !first.getRawPeriodText().isBlank()
                        ? first.getRawPeriodText().trim() : "(Missing Period)";
                default -> "";
            };
            // NEVER leak a period timing into SUBJECT secondaryHint (subject name field).
            String secondary = switch (category) {
                case "FACULTY" -> first.getRawSubjectText();
                case "PERIOD" -> first.getRawTimeText();
                default -> null;
            };
            items.add(new UnresolvedItemDto(
                    category,
                    raw,
                    secondary,
                    "PERIOD".equals(category) ? first.getStartTime() : null,
                    "PERIOD".equals(category) ? first.getEndTime() : null,
                    group.size(),
                    group.stream().map(TimetableImportEntryEntity::getId).toList()
            ));
        }
        return items;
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
                e.getSubjectId(), e.getFacultyAssignmentId(),
                TimetableDatabaseMatcher.readUuidList(e.getAdditionalFacultyAssignmentIdsJson()),
                TimetableTextParser.splitFacultyTokens(e.getRawFacultyText()),
                e.getClassroomId(), e.getClassType(),
                e.isBreakSlot(), e.getSpanPeriods(),
                e.isFacultyExemptConfirmed(), e.getFacultyExemptConfirmedBy(), e.isPeriodTimingConfirmed(),
                e.getMatchStatus(), e.getConfidenceNote(),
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
