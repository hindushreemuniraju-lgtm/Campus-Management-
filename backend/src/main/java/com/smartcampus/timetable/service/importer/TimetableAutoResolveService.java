package com.smartcampus.timetable.service.importer;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.domain.TeacherStatus;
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
import com.smartcampus.timetable.domain.RoomType;
import com.smartcampus.timetable.domain.TimetableAliasType;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoActivityActionDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoAssignFacultyResultDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoAssignmentActionDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoClassroomActionDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoEntryCorrectionDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoPeriodActionDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoReplacedEntryDiffDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoResolveApplyRequest;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoResolveApplyResultDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoResolveBlockerDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoResolvePreviewDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.AutoSubjectActionDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportEntryDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportJobDetailDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.MatchedTeacherCandidateDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.TimetableFacultyContextDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.TimetableFacultyStatusDto;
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
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportJobJpaRepository;
import com.smartcampus.timetable.service.importer.DocumentLegendParser.DocumentLegend;
import com.smartcampus.timetable.service.importer.DocumentLegendParser.LegendEntry;
import com.smartcampus.timetable.service.importer.TimetableDocumentExtractor.DocumentInsights;
import com.smartcampus.timetable.service.importer.TimetableDocumentExtractor.ExtractionOutput;
import com.smartcampus.timetable.service.importer.TimetableDocumentExtractor.HeaderPeriodSpec;
import com.smartcampus.timetable.service.importer.TimetableTextParser.RawSlotCandidate;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Orchestrates one-click preview and transactional application of automated timetable
 * resolution: extracts header periods/breaks and bottom legend metadata from the stored
 * document, matches existing ACTIVE faculty (including joint co-faculty and unique initial
 * order matches), prepares missing academic records without fabricating dummy teachers or
 * aliases, preserves Asia/Kolkata local times, repairs non-admin-edited entries in place,
 * and revalidates without bypassing any publication constraints.
 */
@Service
public class TimetableAutoResolveService {

    private static final Logger log = LoggerFactory.getLogger(TimetableAutoResolveService.class);

    private final TimetableImportJobJpaRepository jobRepository;
    private final TimetableImportEntryJpaRepository entryRepository;
    private final TimetableAliasJpaRepository aliasRepository;
    private final SecureTimetableFileService fileService;
    private final TimetableDocumentExtractor extractor;
    private final DocumentLegendParser legendParser;
    private final TimetableDatabaseMatcher matcher;
    private final SubjectJpaRepository subjectRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final TeacherJpaRepository teacherRepository;
    private final ClassroomJpaRepository classroomRepository;
    private final PeriodConfigurationJpaRepository periodRepository;
    private final TimetableEntryJpaRepository timetableEntryRepository;
    private final TimetableActivityPolicyJpaRepository activityPolicyRepository;
    private final AcademicYearJpaRepository yearRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final SemesterJpaRepository semesterRepository;
    private final SectionJpaRepository sectionRepository;
    private final IntelligentTimetableImportService importService;
    private final AuthAuditService auditService;
    private final Clock clock;
    private final String campusTimezone;

    public TimetableAutoResolveService(
            TimetableImportJobJpaRepository jobRepository,
            TimetableImportEntryJpaRepository entryRepository,
            TimetableAliasJpaRepository aliasRepository,
            SecureTimetableFileService fileService,
            TimetableDocumentExtractor extractor,
            DocumentLegendParser legendParser,
            TimetableDatabaseMatcher matcher,
            SubjectJpaRepository subjectRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            TeacherJpaRepository teacherRepository,
            ClassroomJpaRepository classroomRepository,
            PeriodConfigurationJpaRepository periodRepository,
            TimetableEntryJpaRepository timetableEntryRepository,
            TimetableActivityPolicyJpaRepository activityPolicyRepository,
            AcademicYearJpaRepository yearRepository,
            DepartmentJpaRepository departmentRepository,
            SemesterJpaRepository semesterRepository,
            SectionJpaRepository sectionRepository,
            IntelligentTimetableImportService importService,
            AuthAuditService auditService,
            Clock clock,
            @Value("${smartcampus.campus.timezone:Asia/Kolkata}") String campusTimezone
    ) {
        this.jobRepository = jobRepository;
        this.entryRepository = entryRepository;
        this.aliasRepository = aliasRepository;
        this.fileService = fileService;
        this.extractor = extractor;
        this.legendParser = legendParser;
        this.matcher = matcher;
        this.subjectRepository = subjectRepository;
        this.assignmentRepository = assignmentRepository;
        this.teacherRepository = teacherRepository;
        this.classroomRepository = classroomRepository;
        this.periodRepository = periodRepository;
        this.timetableEntryRepository = timetableEntryRepository;
        this.activityPolicyRepository = activityPolicyRepository;
        this.yearRepository = yearRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.importService = importService;
        this.auditService = auditService;
        this.clock = clock;
        this.campusTimezone = campusTimezone;
    }

    private record ComputedPlan(
            AutoResolvePreviewDto preview,
            DocumentInsights insights,
            ExtractionOutput freshExtraction,
            boolean useFreshExtraction,
            boolean structuralCorruptionDetected,
            Set<UUID> staleAdminEntryIds,
            Set<UUID> validAdminEntryIds
    ) {}

    private record PlannedAssignmentKey(String normSubjCode, String normTeacherToken) {}

    @Transactional(readOnly = true)
    public AutoResolvePreviewDto previewAutoResolve(UUID jobId) {
        return previewAutoResolve(jobId, false);
    }

    @Transactional(readOnly = true)
    public AutoResolvePreviewDto previewAutoResolve(UUID jobId, boolean freshAnalysis) {
        return buildPlan(requireEditableJob(jobId), freshAnalysis).preview();
    }

    @Transactional(readOnly = true)
    public TimetableFacultyContextDto getFacultyContext(UUID jobId) {
        TimetableImportJobEntity job = requireJob(jobId);
        List<TimetableImportEntryEntity> existingEntries = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        DocumentInsights insights = null;
        boolean sourceRead = false;
        if (job.getTempStorageKey() != null) {
            try {
                byte[] bytes = fileService.readStoredBytes(job.getTempStorageKey());
                insights = extractor.extractDocumentInsights(job.getSourceFormat(), bytes, job.getSelectedPages());
                sourceRead = true;
            } catch (IOException ex) {
                log.warn("Faculty context could not read stored document for job {}: {}", jobId, ex.getMessage());
            }
        }
        DocumentLegend legend = insights != null && insights.legend() != null
                ? insights.legend()
                : new DocumentLegend(List.of(), Map.of(), Map.of(), List.of());

        AcademicYearEntity year = job.getAcademicYearId() != null ? yearRepository.findById(job.getAcademicYearId()).orElse(null) : null;
        DepartmentEntity dept = job.getDepartmentId() != null ? departmentRepository.findById(job.getDepartmentId()).orElse(null) : null;
        SemesterEntity sem = job.getSemesterId() != null ? semesterRepository.findById(job.getSemesterId()).orElse(null) : null;
        SectionEntity sec = job.getSectionId() != null ? sectionRepository.findById(job.getSectionId()).orElse(null) : null;

        List<SubjectEntity> allSubjects = subjectRepository.findAll();
        Map<String, SubjectEntity> subjectByNormCode = new HashMap<>();
        for (SubjectEntity s : allSubjects) {
            subjectByNormCode.put(TimetableDatabaseMatcher.normalize(s.getCode().value()), s);
        }
        List<TeacherEntity> activeTeachers = teacherRepository.findAll().stream()
                .filter(t -> t.getTeacherStatus() == TeacherStatus.ACTIVE)
                .toList();
        List<FacultyAssignmentEntity> scopedAssignments = job.getSectionId() != null
                ? assignmentRepository.findBySectionIdAndActiveTrue(job.getSectionId()).stream()
                        .filter(a -> job.getAcademicYearId() == null || a.getAcademicYear().getId().equals(job.getAcademicYearId()))
                        .toList()
                : assignmentRepository.findAll().stream().filter(FacultyAssignmentEntity::isActive).toList();

        List<PlannedSlot> slots = buildPlannedSlots(existingEntries, null, false, legend);
        String deptCode = dept != null ? dept.getCode().value() : null;
        List<TimetableFacultyStatusDto> facultyStatuses = buildFacultyStatuses(
                job, slots, legend, subjectByNormCode, activeTeachers, scopedAssignments, deptCode);

        int reg = (int) facultyStatuses.stream().filter(f -> "REGISTERED".equals(f.status())).count();
        int mis = (int) facultyStatuses.stream().filter(f -> "MISSING".equals(f.status())).count();
        int amb = (int) facultyStatuses.stream().filter(f -> "AMBIGUOUS".equals(f.status())).count();

        return new TimetableFacultyContextDto(
                job.getId(),
                job.getOriginalFilename(),
                job.getJobStatus(),
                job.getAcademicYearId(),
                year != null ? year.getYearLabel() : null,
                job.getDepartmentId(),
                deptCode,
                dept != null ? dept.getName() : null,
                job.getSemesterId(),
                sem != null ? Integer.valueOf(sem.getSemesterNumber()) : null,
                job.getSectionId(),
                sec != null ? sec.getSectionName() : null,
                job.getEffectiveFrom(),
                job.getEffectiveTo(),
                sourceRead,
                !legend.entries().isEmpty(),
                facultyStatuses.size(),
                reg,
                mis,
                amb,
                facultyStatuses
        );
    }

    @Transactional(readOnly = true)
    public byte[] generateMissingFacultyTemplate(UUID jobId, String format) {
        TimetableFacultyContextDto ctx = getFacultyContext(jobId);
        List<TimetableFacultyStatusDto> missingOnly = ctx.faculty().stream()
                .filter(f -> "MISSING".equals(f.status()))
                .toList();

        String[] headers = {
                "faculty_id", "first_name", "last_name", "email",
                "mobile_number", "department_code", "designation", "joining_date"
        };

        if ("xlsx".equalsIgnoreCase(format)) {
            try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                Sheet sheet = wb.createSheet("MissingFaculty");
                Row h = sheet.createRow(0);
                for (int c = 0; c < headers.length; c++) {
                    h.createCell(c).setCellValue(headers[c]);
                }
                for (int r = 0; r < missingOnly.size(); r++) {
                    TimetableFacultyStatusDto f = missingOnly.get(r);
                    Row row = sheet.createRow(r + 1);
                    // NEVER fabricate faculty_id, email, mobile_number, designation, or joining_date
                    row.createCell(0).setCellValue("");
                    row.createCell(1).setCellValue(f.suggestedFirstName() != null ? f.suggestedFirstName() : "");
                    row.createCell(2).setCellValue(f.suggestedLastName() != null ? f.suggestedLastName() : "");
                    row.createCell(3).setCellValue("");
                    row.createCell(4).setCellValue("");
                    row.createCell(5).setCellValue(f.suggestedDepartmentCode() != null ? f.suggestedDepartmentCode() : "");
                    row.createCell(6).setCellValue("");
                    row.createCell(7).setCellValue("");
                }
                for (int c = 0; c < headers.length; c++) {
                    sheet.autoSizeColumn(c);
                }

                Sheet info = wb.createSheet("Instructions");
                String[] lines = {
                        "SmartCampus — Prefilled Missing Faculty Template",
                        "Source Timetable: " + ctx.originalFilename(),
                        "Context: " + (ctx.academicYearLabel() != null ? ctx.academicYearLabel() : "?")
                                + " | " + (ctx.departmentCode() != null ? ctx.departmentCode() : "?")
                                + " | Sem " + (ctx.semesterNumber() != null ? ctx.semesterNumber() : "?")
                                + " | Sec " + (ctx.sectionName() != null ? ctx.sectionName() : "?"),
                        "Total Unique Faculty Extracted: " + ctx.totalUniqueFaculty(),
                        "Already Registered (excluded): " + ctx.registeredCount(),
                        "Missing Faculty Rows Below: " + missingOnly.size(),
                        "Ambiguous (verify manually before registering): " + ctx.ambiguousCount(),
                        "IMPORTANT: faculty_id, email, mobile_number, and designation are intentionally left blank. Fill official values before uploading. SmartCampus never fabricates credentials or duplicate accounts.",
                        "All newly registered accounts start in PENDING_ACTIVATION state and receive secure activation links."
                };
                for (int i = 0; i < lines.length; i++) {
                    info.createRow(i).createCell(0).setCellValue(lines[i]);
                }
                info.autoSizeColumn(0);
                wb.write(out);
                return out.toByteArray();
            } catch (IOException ex) {
                throw new IllegalStateException("Failed to generate missing faculty Excel template", ex);
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", headers)).append('\n');
        for (TimetableFacultyStatusDto f : missingOnly) {
            sb.append(',')
                    .append(csvEsc(f.suggestedFirstName())).append(',')
                    .append(csvEsc(f.suggestedLastName())).append(',')
                    .append(',')
                    .append(',')
                    .append(csvEsc(f.suggestedDepartmentCode())).append(',')
                    .append(',')
                    .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public AutoAssignFacultyResultDto autoAssignFaculty(UUID jobId, String adminIdentifier) {
        TimetableImportJobEntity job = requireEditableJob(jobId);
        if (job.getAcademicYearId() == null || job.getDepartmentId() == null
                || job.getSemesterId() == null || job.getSectionId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Academic Year, Department, Semester, and Section must be selected before automatic assignment.");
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

        TimetableFacultyContextDto ctx = getFacultyContext(jobId);
        Map<String, SubjectEntity> subjectByNormCode = new HashMap<>();
        for (SubjectEntity s : subjectRepository.findAll()) {
            subjectByNormCode.put(TimetableDatabaseMatcher.normalize(s.getCode().value()), s);
        }

        LocalDate effFrom = job.getEffectiveFrom() != null ? job.getEffectiveFrom()
                : (year.getPeriod() != null ? year.getPeriod().getStartDate() : LocalDate.now(clock));
        LocalDate effTo = job.getEffectiveTo() != null ? job.getEffectiveTo()
                : (year.getPeriod() != null ? year.getPeriod().getEndDate() : null);
        Instant now = clock.instant();

        int created = 0;
        int reused = 0;
        int aliasesCreated = 0;
        Set<String> missingSubjectCodes = new LinkedHashSet<>();

        for (TimetableFacultyStatusDto f : ctx.faculty()) {
            if (!"REGISTERED".equals(f.status()) || f.matchedTeacherId() == null) continue;
            TeacherEntity teacher = teacherRepository.findById(f.matchedTeacherId()).orElse(null);
            if (teacher == null || teacher.getTeacherStatus() != TeacherStatus.ACTIVE) continue;

            for (String tok : f.sourceTokens()) {
                if (TimetableTextParser.isPlaceholderFacultyLabel(tok)) continue;
                String stripped = TimetableDatabaseMatcher.stripHonorific(tok);
                if (saveAliasIfAbsent(TimetableAliasType.FACULTY, stripped, teacher.getId(),
                        teacher.getFacultyId().value() + " - " + teacher.getFirstName() + " " + teacher.getLastName(),
                        dept.getId(), adminIdentifier, now)) {
                    aliasesCreated++;
                }
            }

            for (String subjCode : f.subjectCodes()) {
                SubjectEntity sub = subjectByNormCode.get(TimetableDatabaseMatcher.normalize(subjCode));
                if (sub == null) {
                    missingSubjectCodes.add(subjCode);
                    continue;
                }
                var existingOpt = assignmentRepository.findByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId(
                        teacher.getId(), sub.getId(), section.getId(), year.getId());
                if (existingOpt.isPresent()) {
                    reused++;
                } else {
                    FacultyAssignmentEntity entity = assignmentRepository.save(new FacultyAssignmentEntity(
                            UUID.randomUUID(), teacher, sub, dept, section, year, effFrom, effTo, true
                    ));
                    created++;
                    auditService.record(adminIdentifier, entity.getId(), "FACULTY_ASSIGNMENT_CREATED",
                            "SUCCESS", teacher.getFacultyId().value() + " -> " + sub.getCode().value()
                                    + " (" + dept.getCode().value() + " Sec " + section.getSectionName() + ")");
                }
            }
        }

        ImportJobDetailDto detail = importService.revalidateJob(jobId, adminIdentifier);
        List<TimetableFacultyStatusDto> ambiguous = ctx.faculty().stream()
                .filter(f -> "AMBIGUOUS".equals(f.status())).toList();
        List<TimetableFacultyStatusDto> missing = ctx.faculty().stream()
                .filter(f -> "MISSING".equals(f.status())).toList();

        auditService.record(adminIdentifier, jobId, "TIMETABLE_AUTO_ASSIGN_FACULTY", "SUCCESS",
                String.format("created=%d, reused=%d, aliases=%d, ambiguous=%d, missing=%d, missingSubj=%d",
                        created, reused, aliasesCreated, ambiguous.size(), missing.size(), missingSubjectCodes.size()));

        return new AutoAssignFacultyResultDto(
                created, reused, aliasesCreated, ambiguous, missing, new ArrayList<>(missingSubjectCodes), detail
        );
    }

    @Transactional
    public AutoResolveApplyResultDto applyAutoResolve(
            UUID jobId,
            AutoResolveApplyRequest rawReq,
            String adminIdentifier
    ) {
        AutoResolveApplyRequest req = rawReq != null ? rawReq : AutoResolveApplyRequest.defaults();
        TimetableImportJobEntity job = requireEditableJob(jobId);
        if (job.getAcademicYearId() == null || job.getDepartmentId() == null
                || job.getSemesterId() == null || job.getSectionId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Academic Year, Department, Semester, and Section must be selected before Auto Resolve.");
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

        ComputedPlan plan = buildPlan(job, req.shouldRunFreshAnalysis());
        Instant now = clock.instant();

        int subjectsCreated = 0;
        int subjectsUpdated = 0;
        int periodsCreated = 0;
        int periodsUpdated = 0;
        int classroomsCreated = 0;
        int assignmentsCreated = 0;
        int assignmentsReused = 0;
        int aliasesCreated = 0;
        int aliasesUpdated = 0;
        int entriesCorrected = 0;
        int activitiesConfirmed = 0;

        // 1. Apply subject name fixes and create missing subjects (never using timings as names)
        Map<String, SubjectEntity> subjectByNormCode = new HashMap<>();
        for (SubjectEntity s : subjectRepository.findAll()) {
            subjectByNormCode.put(TimetableDatabaseMatcher.normalize(s.getCode().value()), s);
        }

        for (AutoSubjectActionDto sAct : plan.preview().subjects()) {
            if ("UPDATE_NAME".equals(sAct.action()) && req.applySubjectFixes()) {
                if (TimetableTextParser.looksLikeTimeRange(sAct.subjectName())) continue;
                SubjectEntity target = sAct.existingSubjectId() != null
                        ? subjectRepository.findById(sAct.existingSubjectId()).orElse(null)
                        : subjectByNormCode.get(TimetableDatabaseMatcher.normalize(sAct.subjectCode()));
                if (target != null && !target.getName().equals(sAct.subjectName())) {
                    target.setName(sAct.subjectName());
                    subjectRepository.save(target);
                    subjectByNormCode.put(TimetableDatabaseMatcher.normalize(target.getCode().value()), target);
                    subjectsUpdated++;
                    auditService.record(adminIdentifier, target.getId(), "SUBJECT_NAME_FIXED_FROM_LEGEND",
                            "SUCCESS", target.getCode().value() + " -> " + sAct.subjectName());
                }
            } else if ("CREATE".equals(sAct.action())) {
                boolean isActivityTemplate = "ACTIVITY_TEMPLATE".equals(sAct.source());
                if (isActivityTemplate && !req.confirmActivitySubjects()) continue;
                if (!isActivityTemplate && !req.applyMissingSubjects()) continue;
                if (sAct.subjectCode() == null || sAct.subjectCode().isBlank()
                        || sAct.subjectName() == null || sAct.subjectName().isBlank()
                        || TimetableTextParser.looksLikeTimeRange(sAct.subjectName())) {
                    continue;
                }
                String normCode = TimetableDatabaseMatcher.normalize(sAct.subjectCode());
                SubjectEntity existing = subjectByNormCode.get(normCode);
                if (existing == null) {
                    String safeCode = sAct.subjectCode().trim().toUpperCase(Locale.ROOT);
                    if (safeCode.length() > 12) safeCode = safeCode.substring(0, 12);
                    SubjectEntity created = subjectRepository.save(new SubjectEntity(
                            UUID.randomUUID(),
                            new SubjectCode(safeCode),
                            sAct.subjectName().trim(),
                            sAct.credits(),
                            sAct.subjectType() != null ? sAct.subjectType() : SubjectType.THEORY,
                            true
                    ));
                    subjectByNormCode.put(normCode, created);
                    existing = created;
                    subjectsCreated++;
                    auditService.record(adminIdentifier, created.getId(), "SUBJECT_CREATED_AUTO_RESOLVE",
                            "SUCCESS", created.getCode().value() + " (" + created.getSubjectType() + ")");
                }
                for (String alias : sAct.sourceAliases()) {
                    if (saveAliasIfAbsent(TimetableAliasType.SUBJECT, alias, existing.getId(),
                            existing.getCode().value() + " - " + existing.getName(),
                            dept.getId(), adminIdentifier, now)) {
                        aliasesCreated++;
                    }
                }
            } else if ("LINK_EXISTING".equals(sAct.action())) {
                SubjectEntity existing = subjectByNormCode.get(TimetableDatabaseMatcher.normalize(sAct.subjectCode()));
                if (existing != null) {
                    for (String alias : sAct.sourceAliases()) {
                        if (saveAliasIfAbsent(TimetableAliasType.SUBJECT, alias, existing.getId(),
                                existing.getCode().value() + " - " + existing.getName(),
                                dept.getId(), adminIdentifier, now)) {
                            aliasesCreated++;
                        }
                    }
                }
            }
        }

        // Clean stale SUBJECT alias target_label strings that still display a period timing or old abbreviation
        if (req.updateStaleAliasLabels()) {
            for (TimetableAliasEntity alias : aliasRepository.findByActiveTrueOrderByAliasTypeAscAliasTextAsc()) {
                if (alias.getAliasType() != TimetableAliasType.SUBJECT) continue;
                String lbl = alias.getTargetLabel() != null ? alias.getTargetLabel() : "";
                String[] parts = lbl.split("\\s*-\\s*", 2);
                if (parts.length == 2) {
                    SubjectEntity sub = subjectRepository.findById(alias.getTargetId()).orElse(null);
                    if (sub != null && !TimetableTextParser.looksLikeTimeRange(sub.getName())) {
                        String expected = sub.getCode().value() + " - " + sub.getName();
                        boolean staleTiming = TimetableTextParser.looksLikeTimeRange(parts[1]);
                        boolean staleAbbrev = parts[1].trim().length() <= 6 && !expected.equals(lbl);
                        if (staleTiming || staleAbbrev) {
                            alias.setTargetLabel(expected);
                            alias.setUpdatedAt(now);
                            aliasRepository.save(alias);
                            aliasesUpdated++;
                        }
                    }
                }
            }
        }

        // 2. Apply period & break configurations (Asia/Kolkata local times, zero single-period lab extension)
        Map<Integer, PeriodConfigurationEntity> periodByNumber = new HashMap<>();
        for (PeriodConfigurationEntity p : periodRepository.findAllByOrderByDisplayOrderAsc()) {
            periodByNumber.put(p.getPeriodNumber(), p);
        }
        // Two-pass period update: update existing timings first (safe non-overlapping check skipped if replaced together)
        if (req.applyPeriodUpdates()) {
            for (AutoPeriodActionDto pAct : plan.preview().periods()) {
                if (!"UPDATE_TIMING".equals(pAct.action()) || pAct.existingPeriodId() == null) continue;
                PeriodConfigurationEntity existing = periodRepository.findById(pAct.existingPeriodId()).orElse(null);
                if (existing == null) continue;
                existing.update(pAct.label(), pAct.proposedStartTime(), pAct.proposedEndTime(),
                        pAct.periodType(), pAct.displayOrder(), true);
                periodRepository.save(existing);
                periodByNumber.put(existing.getPeriodNumber(), existing);
                periodsUpdated++;
                auditService.record(adminIdentifier, existing.getId(), "PERIOD_TIMING_UPDATED_AUTO_RESOLVE",
                        "SUCCESS", existing.getLabel() + " -> " + pAct.proposedStartTime() + "-" + pAct.proposedEndTime());
            }
        }
        if (req.applyPeriods()) {
            for (AutoPeriodActionDto pAct : plan.preview().periods()) {
                if (!"CREATE".equals(pAct.action())) continue;
                if (periodByNumber.containsKey(pAct.periodNumber())) continue;
                PeriodConfigurationEntity created = periodRepository.save(new PeriodConfigurationEntity(
                        UUID.randomUUID(), pAct.periodNumber(), pAct.label(),
                        pAct.proposedStartTime(), pAct.proposedEndTime(),
                        pAct.periodType(), pAct.displayOrder(), true
                ));
                periodByNumber.put(created.getPeriodNumber(), created);
                periodsCreated++;
                auditService.record(adminIdentifier, created.getId(), "PERIOD_CREATED_AUTO_RESOLVE",
                        "SUCCESS", created.getLabel() + " " + created.getStartTime() + "-" + created.getEndTime());
            }
        }

        // 3. Apply missing classrooms
        Map<String, ClassroomEntity> roomByNorm = new HashMap<>();
        for (ClassroomEntity c : classroomRepository.findAll()) {
            roomByNorm.put(TimetableDatabaseMatcher.normalize(c.getRoomCode()), c);
        }
        if (req.applyClassrooms()) {
            for (AutoClassroomActionDto cAct : plan.preview().classrooms()) {
                if (!"CREATE".equals(cAct.action())) continue;
                String norm = TimetableDatabaseMatcher.normalize(cAct.roomCode());
                if (roomByNorm.containsKey(norm)) continue;
                ClassroomEntity created = classroomRepository.save(new ClassroomEntity(
                        UUID.randomUUID(), cAct.roomCode(), cAct.roomName(), cAct.building(),
                        cAct.roomType() != null ? cAct.roomType() : RoomType.CLASSROOM,
                        cAct.capacity() > 0 ? cAct.capacity() : 60, true
                ));
                roomByNorm.put(norm, created);
                classroomsCreated++;
            }
        }

        // 4. Create / reuse single & joint faculty assignments (reusing existing ACTIVE faculty only!)
        LocalDate effFrom = job.getEffectiveFrom() != null ? job.getEffectiveFrom()
                : (year.getPeriod() != null ? year.getPeriod().getStartDate() : LocalDate.now(clock));
        LocalDate effTo = job.getEffectiveTo() != null ? job.getEffectiveTo()
                : (year.getPeriod() != null ? year.getPeriod().getEndDate() : null);

        if (req.applyAssignments()) {
            for (AutoAssignmentActionDto aAct : plan.preview().assignments()) {
                if ("UNRESOLVED".equals(aAct.action()) || aAct.teacherId() == null) continue;
                if ("UNIQUE_INITIAL_ORDER".equals(aAct.matchType()) && !req.confirmInitialOrderMatches()) continue;
                SubjectEntity sub = aAct.subjectId() != null
                        ? subjectRepository.findById(aAct.subjectId()).orElse(null)
                        : subjectByNormCode.get(TimetableDatabaseMatcher.normalize(aAct.subjectCode()));
                TeacherEntity teacher = teacherRepository.findById(aAct.teacherId()).orElse(null);
                if (sub == null || teacher == null || teacher.getTeacherStatus() != TeacherStatus.ACTIVE) continue;

                var existingOpt = assignmentRepository.findByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId(
                        teacher.getId(), sub.getId(), section.getId(), year.getId());
                if (existingOpt.isPresent()) {
                    assignmentsReused++;
                } else {
                    FacultyAssignmentEntity created = assignmentRepository.save(new FacultyAssignmentEntity(
                            UUID.randomUUID(), teacher, sub, dept, section, year, effFrom, effTo, true
                    ));
                    assignmentsCreated++;
                    auditService.record(adminIdentifier, created.getId(), "FACULTY_ASSIGNMENT_CREATED",
                            "SUCCESS", teacher.getFacultyId().value() + " -> " + sub.getCode().value()
                                    + " (" + dept.getCode().value() + " Sec " + section.getSectionName() + ")");
                }
                if (aAct.saveAlias() && aAct.sourceToken() != null
                        && !TimetableTextParser.isPlaceholderFacultyLabel(aAct.sourceToken())) {
                    if (saveAliasIfAbsent(TimetableAliasType.FACULTY,
                            TimetableDatabaseMatcher.stripHonorific(aAct.sourceToken()),
                            teacher.getId(),
                            teacher.getFacultyId().value() + " - " + teacher.getFirstName() + " " + teacher.getLastName(),
                            dept.getId(), adminIdentifier, now)) {
                        aliasesCreated++;
                    }
                }
            }
        }

        // 5. Refresh entries safely from clean extraction while preserving valid admin corrections
        List<TimetableImportEntryEntity> existingEntries = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        if (req.applyEntryCorrections() && plan.useFreshExtraction() && plan.freshExtraction() != null) {
            boolean replaceStaleAdmin = req.shouldReplaceStaleAdminEntries();
            List<TimetableImportEntryEntity> preserved = existingEntries.stream()
                    .filter(e -> e.isResolvedByAdmin()
                            && (!replaceStaleAdmin || !plan.staleAdminEntryIds().contains(e.getId())))
                    .toList();
            Set<UUID> preservedIds = new LinkedHashSet<>();
            for (TimetableImportEntryEntity pe : preserved) {
                preservedIds.add(pe.getId());
            }
            List<TimetableImportEntryEntity> toDelete = existingEntries.stream()
                    .filter(e -> !preservedIds.contains(e.getId()))
                    .toList();
            entryRepository.deleteAll(toDelete);
            entryRepository.flush();

            Set<String> preservedByPeriod = new LinkedHashSet<>();
            Set<String> preservedByStartTime = new LinkedHashSet<>();
            for (TimetableImportEntryEntity pe : preserved) {
                if (pe.getDayOfWeek() != null && pe.getRawPeriodText() != null) {
                    preservedByPeriod.add(pe.getDayOfWeek().name() + ":" + TimetableDatabaseMatcher.normalize(pe.getRawPeriodText()));
                }
                if (pe.getDayOfWeek() != null && pe.getStartTime() != null) {
                    preservedByStartTime.add(pe.getDayOfWeek().name() + "@" + pe.getStartTime());
                }
            }

            int rowIdx = preserved.stream().mapToInt(TimetableImportEntryEntity::getRowIndex).max().orElse(-1) + 1;
            for (RawSlotCandidate slot : plan.freshExtraction().slots()) {
                if (slot.parsedDay() != null) {
                    String pKey = slot.rawPeriodText() != null
                            ? slot.parsedDay().name() + ":" + TimetableDatabaseMatcher.normalize(slot.rawPeriodText())
                            : null;
                    String tKey = slot.parsedStartTime() != null
                            ? slot.parsedDay().name() + "@" + slot.parsedStartTime()
                            : null;
                    if ((pKey != null && preservedByPeriod.contains(pKey))
                            || (tKey != null && preservedByStartTime.contains(tKey))) {
                        continue;
                    }
                }
                TimetableImportEntryEntity entity = new TimetableImportEntryEntity(
                        UUID.randomUUID(), jobId, rowIdx++, slot.pageNumber(),
                        slot.breakSlot() ? ImportMatchStatus.BREAK_IGNORED : ImportMatchStatus.UNRECOGNIZED, now
                );
                entity.setRawDayText(slot.rawDayText());
                entity.setRawPeriodText(slot.rawPeriodText());
                entity.setRawTimeText(slot.rawTimeText());
                entity.setRawSubjectText(slot.rawSubjectText());
                entity.setRawFacultyText(slot.rawFacultyText());
                entity.setRawRoomText(slot.rawRoomText());
                entity.setRawClassTypeText(slot.rawClassTypeText());
                entity.setRawBatchText(slot.rawBatchText());
                entity.setDayOfWeek(slot.parsedDay());
                entity.setStartTime(slot.parsedStartTime());
                entity.setEndTime(slot.parsedEndTime());
                entity.setBreakSlot(slot.breakSlot());
                entity.setSpanPeriods(Math.max(1, slot.spanPeriods()));
                if (!slot.breakSlot()) {
                    entity.setClassType(TimetableDatabaseMatcher.parseClassType(
                            slot.rawClassTypeText(), slot.rawSubjectText(), Math.max(1, slot.spanPeriods())));
                }
                entryRepository.save(entity);
                entriesCorrected++;
            }
            entryRepository.flush();
        } else if (req.applyEntryCorrections()) {
            // Repair existing entries' shifted Asia/Kolkata local times, period labels, and legend mappings in place
            for (TimetableImportEntryEntity entry : existingEntries) {
                if (entry.isBreakSlot()) continue;
                boolean isStaleAdmin = entry.isResolvedByAdmin() && plan.staleAdminEntryIds().contains(entry.getId());
                if (entry.isResolvedByAdmin() && !(req.shouldReplaceStaleAdminEntries() && isStaleAdmin)) continue;
                boolean changed = false;
                if (isStaleAdmin) {
                    entry.setResolvedByAdmin(false);
                    changed = true;
                }
                if (entry.getRawTimeText() != null && !entry.getRawTimeText().isBlank()) {
                    LocalTime[] parsed = TimetableTextParser.parseTimeRange(entry.getRawTimeText());
                    if (parsed != null && (!parsed[0].equals(entry.getStartTime()) || !parsed[1].equals(entry.getEndTime()))) {
                        entry.setStartTime(parsed[0]);
                        entry.setEndTime(parsed[1]);
                        changed = true;
                    }
                }
                if (entry.getStartTime() != null) {
                    for (PeriodConfigurationEntity p : periodByNumber.values()) {
                        if (p.getPeriodType() == PeriodType.TEACHING && p.getStartTime().equals(entry.getStartTime())) {
                            if (!p.getId().equals(entry.getPeriodId())) {
                                entry.setPeriodId(p.getId());
                                entry.setRawPeriodText("P" + p.getPeriodNumber());
                                changed = true;
                            }
                            break;
                        }
                    }
                }
                if (plan.insights() != null && plan.insights().legend() != null && entry.getRawSubjectText() != null) {
                    LegendEntry leg = legendParser.resolveCellText(entry.getRawSubjectText(), plan.insights().legend());
                    if (leg != null && !leg.courseCode().equalsIgnoreCase(entry.getRawSubjectText())) {
                        SubjectEntity sub = subjectByNormCode.get(TimetableDatabaseMatcher.normalize(leg.courseCode()));
                        if (sub != null) {
                            if (!java.util.Objects.equals(entry.getSubjectId(), sub.getId())) {
                                entry.setFacultyAssignmentId(null);
                                entry.setAdditionalFacultyAssignmentIdsJson(null);
                            }
                            entry.setSubjectId(sub.getId());
                            entry.setRawSubjectText(sub.getCode().value());
                            changed = true;
                        }
                    }
                }
                if (changed) {
                    entry.setUpdatedAt(now);
                    entryRepository.save(entry);
                    entriesCorrected++;
                }
            }
        }

        // 6. Confirm policy-permitted activities without faculty (ZERO fake teachers/aliases!)
        Map<ClassType, TimetableActivityPolicyEntity> policies = loadPolicyMap();
        Set<UUID> approvedSet = new LinkedHashSet<>(
                req.approvedEntryIdsWithConfirmedNoFaculty() != null
                        ? req.approvedEntryIdsWithConfirmedNoFaculty() : List.of());

        List<TimetableImportEntryEntity> currentEntries = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        for (TimetableImportEntryEntity entry : currentEntries) {
            if (entry.isBreakSlot()) continue;
            List<String> tokens = TimetableTextParser.splitFacultyTokens(entry.getRawFacultyText());
            ClassType ct = entry.getClassType() != null
                    ? entry.getClassType()
                    : TimetableDatabaseMatcher.parseClassType(entry.getRawClassTypeText(), entry.getRawSubjectText(), entry.getSpanPeriods());
            // Auto-link activity entries to created activity template subject if still unmatched
            if (entry.getSubjectId() == null && ct.isActivity() && entry.getRawSubjectText() != null) {
                String proposedCode = activitySubjectCode(ct, entry.getRawSubjectText());
                SubjectEntity sub = subjectByNormCode.get(TimetableDatabaseMatcher.normalize(proposedCode));
                if (sub != null) {
                    entry.setSubjectId(sub.getId());
                }
            }
            boolean shouldConfirm = tokens.isEmpty()
                    && TimetableDatabaseMatcher.isNoFacultyPermitted(ct, policies)
                    && (req.confirmPermittedActivitiesWithoutFaculty() || approvedSet.contains(entry.getId()));
            if (shouldConfirm && !entry.isFacultyExemptConfirmed()) {
                entry.setClassType(ct);
                entry.setFacultyExemptConfirmed(true);
                entry.setFacultyExemptConfirmedBy(adminIdentifier);
                entry.setUpdatedAt(now);
                entryRepository.save(entry);
                activitiesConfirmed++;
            }
        }
        entryRepository.flush();

        // 7. Full revalidation (preserves admin corrections, enforces every publication constraint!)
        ImportJobDetailDto detail = importService.revalidateJob(jobId, adminIdentifier);

        // Compute remaining honest blockers
        List<AutoResolveBlockerDto> remainingBlockers = collectRemainingBlockers(detail);

        auditService.record(adminIdentifier, jobId, "TIMETABLE_AUTO_RESOLVE_APPLIED", "SUCCESS",
                String.format("fresh=%s, replaceStaleAdmin=%s, subj+%d/~%d, per+%d/~%d, room+%d, assign+%d/=%d, alias+%d/~%d, entries~%d, actNoFac=%d, blockers=%d",
                        plan.useFreshExtraction(), req.shouldReplaceStaleAdminEntries(),
                        subjectsCreated, subjectsUpdated, periodsCreated, periodsUpdated, classroomsCreated,
                        assignmentsCreated, assignmentsReused, aliasesCreated, aliasesUpdated,
                        entriesCorrected, activitiesConfirmed, remainingBlockers.size()));

        return new AutoResolveApplyResultDto(
                subjectsCreated,
                subjectsUpdated,
                periodsCreated,
                periodsUpdated,
                classroomsCreated,
                assignmentsCreated,
                assignmentsReused,
                aliasesCreated,
                aliasesUpdated,
                entriesCorrected,
                activitiesConfirmed,
                remainingBlockers,
                detail
        );
    }

    private ComputedPlan buildPlan(TimetableImportJobEntity job, boolean freshAnalysis) {
        List<TimetableImportEntryEntity> existingEntries = entryRepository.findByImportJobIdOrderByRowIndexAsc(job.getId());
        DocumentInsights insights = null;
        ExtractionOutput freshExtraction = null;
        boolean useFresh = false;
        boolean sourceRead = false;
        boolean hasCorruptEntries = false;

        if (job.getTempStorageKey() != null) {
            try {
                byte[] bytes = fileService.readStoredBytes(job.getTempStorageKey());
                insights = extractor.extractDocumentInsights(job.getSourceFormat(), bytes, job.getSelectedPages());
                sourceRead = true;

                hasCorruptEntries = detectStructuralCorruption(existingEntries, insights);
                if ((freshAnalysis || hasCorruptEntries) && insights.tableDetected()) {
                    freshExtraction = extractor.extract(job.getSourceFormat(), bytes, job.getSelectedPages());
                    if (!freshExtraction.slots().isEmpty()
                            && freshExtraction.slots().size() >= Math.max(6, (int) Math.floor(existingEntries.size() * 0.70))) {
                        useFresh = true;
                    }
                }
            } catch (IOException ex) {
                log.warn("Auto Resolve could not read stored document for job {}: {}", job.getId(), ex.getMessage());
            }
        }

        DocumentLegend legend = insights != null && insights.legend() != null
                ? insights.legend()
                : new DocumentLegend(List.of(), Map.of(), Map.of(), List.of());

        List<SubjectEntity> allSubjects = subjectRepository.findAll();
        Map<String, SubjectEntity> subjectByNormCode = new HashMap<>();
        for (SubjectEntity s : allSubjects) {
            subjectByNormCode.put(TimetableDatabaseMatcher.normalize(s.getCode().value()), s);
        }
        List<TeacherEntity> activeTeachers = teacherRepository.findAll().stream()
                .filter(t -> t.getTeacherStatus() == TeacherStatus.ACTIVE)
                .toList();
        List<FacultyAssignmentEntity> scopedAssignments = job.getSectionId() != null
                ? assignmentRepository.findBySectionIdAndActiveTrue(job.getSectionId()).stream()
                        .filter(a -> job.getAcademicYearId() == null || a.getAcademicYear().getId().equals(job.getAcademicYearId()))
                        .toList()
                : assignmentRepository.findAll().stream().filter(FacultyAssignmentEntity::isActive).toList();
        List<ClassroomEntity> allRooms = classroomRepository.findAll();
        List<PeriodConfigurationEntity> allPeriods = periodRepository.findAllByOrderByDisplayOrderAsc();
        Map<UUID, PeriodConfigurationEntity> periodById = new HashMap<>();
        for (PeriodConfigurationEntity p : allPeriods) periodById.put(p.getId(), p);
        Map<ClassType, TimetableActivityPolicyEntity> policies = loadPolicyMap();

        // Classify existing admin-flagged entries as stale/corrupted vs valid overrides
        Set<UUID> staleAdminIds = new LinkedHashSet<>();
        Set<UUID> validAdminIds = new LinkedHashSet<>();
        List<AutoReplacedEntryDiffDto> replacedDiffs = new ArrayList<>();
        classifyAdminEntries(existingEntries, freshExtraction, useFresh, insights, legend, periodById,
                staleAdminIds, validAdminIds, replacedDiffs);

        // Build unified list of planned slots (either fresh clean OCR or existing rows)
        List<PlannedSlot> slots = buildPlannedSlots(existingEntries, freshExtraction, useFresh, legend);

        List<AutoSubjectActionDto> subjectActions = new ArrayList<>();
        Map<String, LegendEntry> primaryLegendByCode = new LinkedHashMap<>();
        for (LegendEntry le : legend.entries()) {
            String norm = TimetableDatabaseMatcher.normalize(le.courseCode());
            if (!le.labVariant()) {
                primaryLegendByCode.putIfAbsent(norm, le);
            } else {
                primaryLegendByCode.putIfAbsent(norm, le);
            }
        }

        Set<String> handledSubjCodes = new LinkedHashSet<>();
        List<AutoResolveBlockerDto> blockers = new ArrayList<>();

        // 1. Existing subjects with timing strings OR abbreviation-only placeholder names (e.g. "os" -> "Operating Systems")
        for (SubjectEntity sub : allSubjects) {
            String norm = TimetableDatabaseMatcher.normalize(sub.getCode().value());
            LegendEntry leg = primaryLegendByCode.get(norm);
            boolean isTiming = TimetableTextParser.looksLikeTimeRange(sub.getName());
            boolean isAbbrevOnly = !isTiming && leg != null && isAbbreviationPlaceholderName(sub, leg);
            if (!isTiming && !isAbbrevOnly) continue;
            if (leg != null && leg.courseName() != null && !leg.courseName().isBlank()
                    && !TimetableTextParser.looksLikeTimeRange(leg.courseName())) {
                subjectActions.add(new AutoSubjectActionDto(
                        "UPDATE_NAME", sub.getId(), sub.getCode().value(), leg.courseName(),
                        sub.getName(), sub.getSubjectType(), sub.getCredits(),
                        List.of(sub.getCode().value()), "LEGEND", isAbbrevOnly,
                        isTiming
                                ? "Replaces period timing with verified bottom-legend course name."
                                : "Existing name (\"" + sub.getName() + "\") is an abbreviation; confirm upgrade to bottom-legend course name."
                ));
                handledSubjCodes.add(norm);
            } else if (isTiming) {
                blockers.add(new AutoResolveBlockerDto(
                        "SUBJECT", sub.getCode().value(),
                        "Subject name is currently a period timing (" + sub.getName() + ") and no verified legend name was found.",
                        List.of()
                ));
            }
        }

        // 2. Legend subjects -> CREATE if missing, LINK_EXISTING if already present
        for (Map.Entry<String, LegendEntry> le : primaryLegendByCode.entrySet()) {
            String norm = le.getKey();
            LegendEntry entry = le.getValue();
            if (handledSubjCodes.contains(norm)) continue;
            SubjectEntity existing = subjectByNormCode.get(norm);
            SubjectType inferredType = DocumentLegendParser.inferSubjectType(entry.courseCode(), entry.courseName());
            short credits = inferredType == SubjectType.ELECTIVE ? (short) 0
                    : (inferredType == SubjectType.LABORATORY || inferredType == SubjectType.PROJECT ? (short) 2 : (short) 4);
            if (existing == null) {
                if (entry.courseName() != null && !entry.courseName().isBlank()
                        && !TimetableTextParser.looksLikeTimeRange(entry.courseName())) {
                    subjectActions.add(new AutoSubjectActionDto(
                            "CREATE", null, entry.courseCode().trim().toUpperCase(Locale.ROOT),
                            entry.courseName().trim(), null, inferredType, credits,
                            collectRawAliasesForCode(slots, entry.courseCode()), "LEGEND", false,
                            "Extracted from bottom legend as " + inferredType + "."
                    ));
                    handledSubjCodes.add(norm);
                }
            } else {
                List<String> aliases = collectRawAliasesForCode(slots, entry.courseCode());
                if (!aliases.isEmpty()) {
                    subjectActions.add(new AutoSubjectActionDto(
                            "LINK_EXISTING", existing.getId(), existing.getCode().value(),
                            existing.getName(), null, existing.getSubjectType(), existing.getCredits(),
                            aliases, "EXISTING_DB", false,
                            "Reuses existing database subject and registers verified abbreviation alias."
                    ));
                }
                handledSubjCodes.add(norm);
            }
        }

        // 3. Periods & breaks from document header (preserve exact Asia/Kolkata local times)
        List<AutoPeriodActionDto> periodActions = new ArrayList<>();
        if (insights != null && !insights.headerPeriods().isEmpty()) {
            Map<Integer, PeriodConfigurationEntity> existingByNum = new HashMap<>();
            for (PeriodConfigurationEntity p : allPeriods) existingByNum.put(p.getPeriodNumber(), p);
            for (HeaderPeriodSpec spec : insights.headerPeriods()) {
                PeriodConfigurationEntity existing = existingByNum.get(spec.periodNumber());
                if (existing == null) {
                    periodActions.add(new AutoPeriodActionDto(
                            "CREATE", null, spec.periodNumber(), spec.label(), spec.periodType(),
                            null, null, spec.startTime(), spec.endTime(), spec.displayOrder(),
                            0L, false, "Extracted from document header (" + campusTimezone + ")."
                    ));
                } else {
                    boolean matches = existing.getStartTime().equals(spec.startTime())
                            && existing.getEndTime().equals(spec.endTime())
                            && existing.getPeriodType() == spec.periodType();
                    if (matches) {
                        periodActions.add(new AutoPeriodActionDto(
                                "REUSE", existing.getId(), existing.getPeriodNumber(), existing.getLabel(),
                                existing.getPeriodType(), existing.getStartTime(), existing.getEndTime(),
                                spec.startTime(), spec.endTime(), existing.getDisplayOrder(),
                                0L, false, "Matches document header."
                        ));
                    } else {
                        long deps = timetableEntryRepository.countByPeriodId(existing.getId());
                        periodActions.add(new AutoPeriodActionDto(
                                "UPDATE_TIMING", existing.getId(), existing.getPeriodNumber(), spec.label(),
                                spec.periodType(), existing.getStartTime(), existing.getEndTime(),
                                spec.startTime(), spec.endTime(), spec.displayOrder(),
                                deps, deps > 0,
                                deps > 0
                                        ? "Impacts " + deps + " existing published/draft timetable entry(s); explicit confirmation required."
                                        : "No existing timetable entries use this period; safe to align with document header."
                        ));
                    }
                }
            }
        } else {
            blockers.add(new AutoResolveBlockerDto(
                    "PERIOD", "Header periods",
                    "Could not extract header period timings from stored document.", List.of()));
        }

        // 4. Classrooms
        List<AutoClassroomActionDto> roomActions = new ArrayList<>();
        Set<String> roomTokens = new LinkedHashSet<>();
        if (insights != null && insights.defaultRoom() != null && !insights.defaultRoom().isBlank()) {
            roomTokens.add(insights.defaultRoom().trim());
        }
        for (PlannedSlot s : slots) {
            if (!s.breakSlot && s.rawRoomText != null && !s.rawRoomText.isBlank()) {
                roomTokens.add(s.rawRoomText.trim());
            }
        }
        for (String rCode : roomTokens) {
            String norm = TimetableDatabaseMatcher.normalize(rCode);
            ClassroomEntity match = allRooms.stream()
                    .filter(c -> TimetableDatabaseMatcher.normalize(c.getRoomCode()).equals(norm))
                    .findFirst().orElse(null);
            if (match != null) {
                roomActions.add(new AutoClassroomActionDto(
                        "REUSE", match.getId(), match.getRoomCode(), match.getRoomName(),
                        match.getBuilding(), match.getRoomType(), match.getCapacity(), "Matches existing classroom."));
            } else {
                RoomType rt = rCode.toUpperCase(Locale.ROOT).contains("LAB") ? RoomType.LABORATORY : RoomType.CLASSROOM;
                roomActions.add(new AutoClassroomActionDto(
                        "CREATE", null, rCode.toUpperCase(Locale.ROOT), "Room " + rCode,
                        "Main Block", rt, 60, "Extracted from timetable header/slot."));
            }
        }

        // 5. Assignments (single + joint co-faculty from BOTH slots and legend!)
        Map<PlannedAssignmentKey, AutoAssignmentAcc> assignAccMap = new LinkedHashMap<>();
        for (PlannedSlot s : slots) {
            if (s.breakSlot) continue;
            if (s.resolvedCode == null || s.resolvedCode.isBlank()) continue;
            List<String> tokens = TimetableTextParser.splitFacultyTokens(s.rawFacultyText);
            boolean joint = tokens.size() > 1;
            for (String tok : tokens) {
                String normKeyTok = TimetableDatabaseMatcher.normalize(TimetableDatabaseMatcher.stripHonorific(tok));
                PlannedAssignmentKey key = new PlannedAssignmentKey(
                        TimetableDatabaseMatcher.normalize(s.resolvedCode), normKeyTok);
                AutoAssignmentAcc acc = assignAccMap.computeIfAbsent(key, k -> new AutoAssignmentAcc(s.resolvedCode, tok, joint));
                acc.occurrenceCount++;
                if (joint) acc.joint = true;
                if (s.entryId != null) acc.entryIds.add(s.entryId);
            }
        }
        for (LegendEntry le : legend.entries()) {
            List<String> tokens = TimetableTextParser.splitFacultyTokens(le.staffNames());
            boolean joint = tokens.size() > 1;
            for (String tok : tokens) {
                String normKeyTok = TimetableDatabaseMatcher.normalize(TimetableDatabaseMatcher.stripHonorific(tok));
                PlannedAssignmentKey key = new PlannedAssignmentKey(
                        TimetableDatabaseMatcher.normalize(le.courseCode()), normKeyTok);
                AutoAssignmentAcc acc = assignAccMap.computeIfAbsent(key, k -> new AutoAssignmentAcc(le.courseCode(), tok, joint));
                if (joint) acc.joint = true;
            }
        }

        List<AutoAssignmentActionDto> assignmentActions = new ArrayList<>();
        Set<String> dedupedTeacherSubj = new LinkedHashSet<>();
        for (AutoAssignmentAcc acc : assignAccMap.values()) {
            String normCode = TimetableDatabaseMatcher.normalize(acc.subjectCode);
            SubjectEntity existingSub = subjectByNormCode.get(normCode);
            String subjName = existingSub != null && !TimetableTextParser.looksLikeTimeRange(existingSub.getName())
                    ? existingSub.getName()
                    : (primaryLegendByCode.get(normCode) != null ? primaryLegendByCode.get(normCode).courseName() : acc.subjectCode);
            List<MatchedTeacherCandidateDto> candidates = matcher.findExistingTeacherCandidates(
                    acc.token, job.getDepartmentId(), existingSub != null ? existingSub.getId() : null,
                    activeTeachers, scopedAssignments);

            MatchedTeacherCandidateDto best = candidates.size() == 1
                    && ("EXACT_ID".equals(candidates.get(0).matchType())
                        || "ALIAS".equals(candidates.get(0).matchType())
                        || "EXACT_NAME".equals(candidates.get(0).matchType())
                        || "UNIQUE_INITIALS".equals(candidates.get(0).matchType())
                        || "UNIQUE_INITIAL_ORDER".equals(candidates.get(0).matchType()))
                    ? candidates.get(0)
                    : null;

            if (best != null) {
                String dedupKey = best.teacherId() + "::" + normCode;
                boolean alreadyPlanned = !dedupedTeacherSubj.add(dedupKey);
                boolean alreadyAssigned = existingSub != null && scopedAssignments.stream()
                        .anyMatch(a -> a.isActive()
                                && a.getTeacher().getId().equals(best.teacherId())
                                && a.getSubject().getId().equals(existingSub.getId()));
                boolean initialOrder = "UNIQUE_INITIAL_ORDER".equals(best.matchType());
                // Even if the teacher-subject assignment was already planned from another token
                // (e.g. "Mr. Chethan M S" on Mon P5 before "MSC" on Wed P5), keep distinct alias tokens
                // so revalidateJob maps every cell token (like "MSC" and "RS") cleanly.
                assignmentActions.add(new AutoAssignmentActionDto(
                        (alreadyAssigned || alreadyPlanned) ? "REUSE" : "CREATE",
                        acc.subjectCode,
                        existingSub != null ? existingSub.getId() : null,
                        subjName,
                        best.teacherId(),
                        best.facultyId(),
                        best.fullName(),
                        acc.token,
                        best.matchType(),
                        !TimetableTextParser.isPlaceholderFacultyLabel(acc.token),
                        acc.joint,
                        acc.occurrenceCount,
                        initialOrder,
                        initialOrder
                                ? "Matched " + acc.token + " to " + best.facultyId() + " (" + best.fullName() + ") by unique initial order; confirm before saving."
                                : (acc.joint ? "Joint co-faculty assignment." : "Matched existing active faculty.")
                ));
            } else {
                assignmentActions.add(new AutoAssignmentActionDto(
                        "UNRESOLVED", acc.subjectCode,
                        existingSub != null ? existingSub.getId() : null,
                        subjName, null, null, null, acc.token,
                        candidates.isEmpty() ? "NOT_FOUND" : "AMBIGUOUS",
                        false, acc.joint, acc.occurrenceCount, true,
                        candidates.isEmpty()
                                ? "No existing active faculty matched \"" + acc.token + "\"."
                                : "Multiple faculty candidates matched \"" + acc.token + "\"; pick explicitly."
                ));
                blockers.add(new AutoResolveBlockerDto(
                        "FACULTY", acc.subjectCode + " · " + acc.token,
                        candidates.isEmpty() ? "Unmatched faculty token." : "Ambiguous faculty token.",
                        acc.entryIds
                ));
            }
        }

        // 6. Activities (Tutorial, Counseling, Department Activity, Community Project)
        Map<String, List<PlannedSlot>> activityGroups = new LinkedHashMap<>();
        for (PlannedSlot s : slots) {
            if (s.breakSlot) continue;
            List<String> tokens = TimetableTextParser.splitFacultyTokens(s.rawFacultyText);
            if (s.classType.isActivity() || tokens.isEmpty()) {
                String label = s.resolvedCode != null ? s.resolvedCode
                        : (s.rawSubjectText != null && !s.rawSubjectText.isBlank() ? s.rawSubjectText : s.classType.name());
                String key = s.classType.name() + "::" + TimetableDatabaseMatcher.normalize(label);
                activityGroups.computeIfAbsent(key, k -> new ArrayList<>()).add(s);
            }
        }

        List<AutoActivityActionDto> activityActions = new ArrayList<>();
        Set<String> addedActivityCodes = new LinkedHashSet<>();
        for (List<PlannedSlot> grp : activityGroups.values()) {
            PlannedSlot first = grp.get(0);
            String label = first.rawSubjectText != null && !first.rawSubjectText.isBlank()
                    ? first.rawSubjectText : first.classType.name();
            boolean hasLegendMatch = first.resolvedCode != null && primaryLegendByCode.containsKey(
                    TimetableDatabaseMatcher.normalize(first.resolvedCode));
            List<String> facLabels = grp.stream()
                    .flatMap(g -> TimetableTextParser.splitFacultyTokens(g.rawFacultyText).stream())
                    .distinct().toList();
            boolean hasFac = !facLabels.isEmpty();
            boolean allowWithout = TimetableDatabaseMatcher.isNoFacultyPermitted(first.classType, policies);
            String proposedCode = hasLegendMatch ? first.resolvedCode : activitySubjectCode(first.classType, label);
            String proposedName = hasLegendMatch
                    ? primaryLegendByCode.get(TimetableDatabaseMatcher.normalize(first.resolvedCode)).courseName()
                    : friendlyActivityName(first.classType, label);
            SubjectEntity existingActSub = subjectByNormCode.get(TimetableDatabaseMatcher.normalize(proposedCode));

            if (!hasLegendMatch && existingActSub == null && addedActivityCodes.add(proposedCode)) {
                subjectActions.add(new AutoSubjectActionDto(
                        "CREATE", null, proposedCode, proposedName, null,
                        SubjectType.ELECTIVE, (short) 0, List.of(label), "ACTIVITY_TEMPLATE", true,
                        "Non-teaching activity template (0 credits, ELECTIVE) required because timetable slots require a subject reference."
                ));
            }
            List<UUID> ids = grp.stream().map(g -> g.entryId).filter(java.util.Objects::nonNull).toList();
            if (!hasFac && !allowWithout) {
                blockers.add(new AutoResolveBlockerDto(
                        "ACTIVITY", label,
                        "Policy requires an assigned faculty member for " + first.classType + ".", ids));
            }
            activityActions.add(new AutoActivityActionDto(
                    first.classType, label, proposedCode, proposedName,
                    existingActSub != null ? existingActSub.getId() : null,
                    allowWithout, !hasFac && allowWithout, hasFac && hasLegendMatch,
                    facLabels, grp.size(), ids,
                    hasFac
                            ? "Matched real faculty (" + String.join(" + ", facLabels) + "); no dummy account needed."
                            : (allowWithout
                                    ? "Policy permits omitting faculty with administrator confirmation; no fake teacher created."
                                    : "Requires faculty assignment before publishing.")
            ));
        }

        // 7. Entry corrections preview
        List<AutoEntryCorrectionDto> corrections = new ArrayList<>();
        if (useFresh && freshExtraction != null) {
            for (int i = 0; i < freshExtraction.slots().size(); i++) {
                RawSlotCandidate fs = freshExtraction.slots().get(i);
                if (fs.breakSlot()) continue;
                corrections.add(new AutoEntryCorrectionDto(
                        null, i, fs.parsedDay(), fs.rawPeriodText(), fs.rawPeriodText(),
                        fs.rawTimeText(), null, null, fs.parsedStartTime(), fs.parsedEndTime(),
                        fs.rawSubjectText(), fs.rawSubjectText(), fs.rawFacultyText(),
                        TimetableTextParser.splitFacultyTokens(fs.rawFacultyText()),
                        TimetableDatabaseMatcher.parseClassType(fs.rawClassTypeText(), fs.rawSubjectText(), fs.spanPeriods()),
                        Math.max(1, fs.spanPeriods()),
                        "Re-extracted clean grid cell with " + campusTimezone + " local times and legend mapping."
                ));
            }
        } else {
            for (TimetableImportEntryEntity e : existingEntries) {
                if (e.isBreakSlot() || e.isResolvedByAdmin()) continue;
                LocalTime[] parsed = e.getRawTimeText() != null ? TimetableTextParser.parseTimeRange(e.getRawTimeText()) : null;
                boolean timeShift = parsed != null && (!parsed[0].equals(e.getStartTime()) || !parsed[1].equals(e.getEndTime()));
                if (timeShift) {
                    corrections.add(new AutoEntryCorrectionDto(
                            e.getId(), e.getRowIndex(), e.getDayOfWeek(), e.getRawPeriodText(), e.getRawPeriodText(),
                            e.getRawTimeText(), e.getStartTime(), e.getEndTime(), parsed[0], parsed[1],
                            e.getRawSubjectText(), e.getRawSubjectText(), e.getRawFacultyText(),
                            TimetableTextParser.splitFacultyTokens(e.getRawFacultyText()),
                            e.getClassType(), e.getSpanPeriods(),
                            "Repairs UTC-shifted local time to exact " + campusTimezone + " timing."
                    ));
                }
            }
        }

        String deptCode = job.getDepartmentId() != null
                ? departmentRepository.findById(job.getDepartmentId()).map(d -> d.getCode().value()).orElse(null)
                : null;
        List<TimetableFacultyStatusDto> facultyStatuses = buildFacultyStatuses(
                job, slots, legend, subjectByNormCode, activeTeachers, scopedAssignments, deptCode);
        int existingFacCount = (int) facultyStatuses.stream().filter(f -> "REGISTERED".equals(f.status())).count();
        int missingFacCount = (int) facultyStatuses.stream().filter(f -> "MISSING".equals(f.status())).count();
        int ambiguousFacCount = (int) facultyStatuses.stream().filter(f -> "AMBIGUOUS".equals(f.status())).count();

        if (job.getAcademicYearId() != null) {
            AcademicYearEntity year = yearRepository.findById(job.getAcademicYearId()).orElse(null);
            if (year != null) {
                try {
                    com.smartcampus.timetable.service.TimetableManagementService
                            .validateDatesWithinAcademicPeriod(job.getEffectiveFrom(), job.getEffectiveTo(), year);
                } catch (ResponseStatusException ex) {
                    blockers.add(new AutoResolveBlockerDto(
                            "DATE",
                            "Effective Dates",
                            ex.getReason() != null ? ex.getReason() : "Stored effective dates are outside the selected academic year.",
                            List.of()
                    ));
                }
            }
        }

        // Consistently validate existing stored primary & co-faculty assignment references in preview too
        if (!useFresh) {
            appendAssignmentContextBlockers(job, existingEntries, blockers);
        }

        int totalTeaching = (int) slots.stream().filter(s -> !s.breakSlot).count();
        int readyCount = Math.max(0, totalTeaching - blockers.size());

        AutoResolvePreviewDto preview = new AutoResolvePreviewDto(
                job.getId(),
                sourceRead,
                !legend.entries().isEmpty(),
                legend.entries().size(),
                insights != null ? insights.headerPeriods().size() : 0,
                insights != null ? insights.defaultRoom() : null,
                campusTimezone,
                legend.counsellors(),
                subjectActions,
                periodActions,
                roomActions,
                assignmentActions,
                activityActions,
                corrections,
                blockers,
                slots.size(),
                readyCount,
                blockers.size(),
                blockers.isEmpty() && !slots.isEmpty(),
                useFresh,
                hasCorruptEntries,
                staleAdminIds.size(),
                validAdminIds.size(),
                replacedDiffs,
                facultyStatuses,
                existingFacCount,
                missingFacCount,
                ambiguousFacCount
        );
        return new ComputedPlan(preview, insights, freshExtraction, useFresh, hasCorruptEntries, staleAdminIds, validAdminIds);
    }

    private List<TimetableFacultyStatusDto> buildFacultyStatuses(
            TimetableImportJobEntity job,
            List<PlannedSlot> slots,
            DocumentLegend legend,
            Map<String, SubjectEntity> subjectByNormCode,
            List<TeacherEntity> activeTeachers,
            List<FacultyAssignmentEntity> scopedAssignments,
            String deptCode
    ) {
        Map<String, FacultyStatusAcc> accMap = new LinkedHashMap<>();

        for (PlannedSlot s : slots) {
            if (s.breakSlot) continue;
            List<String> tokens = TimetableTextParser.splitFacultyTokens(s.rawFacultyText);
            boolean joint = tokens.size() > 1;
            SubjectEntity sub = s.resolvedCode != null
                    ? subjectByNormCode.get(TimetableDatabaseMatcher.normalize(s.resolvedCode))
                    : null;
            for (String tok : tokens) {
                if (TimetableTextParser.isPlaceholderFacultyLabel(tok)) continue;
                registerFacultyToken(accMap, tok, s.resolvedCode, sub, true, false, joint,
                        job.getDepartmentId(), activeTeachers, scopedAssignments);
            }
        }
        if (legend != null) {
            for (LegendEntry le : legend.entries()) {
                List<String> tokens = TimetableTextParser.splitFacultyTokens(le.staffNames());
                boolean joint = tokens.size() > 1;
                SubjectEntity sub = subjectByNormCode.get(TimetableDatabaseMatcher.normalize(le.courseCode()));
                for (String tok : tokens) {
                    if (TimetableTextParser.isPlaceholderFacultyLabel(tok)) continue;
                    registerFacultyToken(accMap, tok, le.courseCode(), sub, false, true, joint,
                            job.getDepartmentId(), activeTeachers, scopedAssignments);
                }
            }
        }

        List<TimetableFacultyStatusDto> out = new ArrayList<>();
        for (FacultyStatusAcc acc : accMap.values()) {
            String src = acc.inGrid && acc.inLegend ? "GRID_AND_LEGEND" : (acc.inLegend ? "LEGEND" : "GRID");
            String status;
            String matchType;
            UUID matchedTeacherId = null;
            String matchedFacultyId = null;
            String matchedFullName = null;
            String accountStatus = null;
            List<String> missingAssigns = new ArrayList<>();

            if (acc.matched != null) {
                status = "REGISTERED";
                matchType = acc.bestMatchType;
                matchedTeacherId = acc.matched.teacherId();
                matchedFacultyId = acc.matched.facultyId();
                matchedFullName = acc.matched.fullName();
                accountStatus = "ACTIVE";
                for (String code : acc.subjectCodes) {
                    SubjectEntity sub = subjectByNormCode.get(TimetableDatabaseMatcher.normalize(code));
                    if (sub == null) continue;
                    boolean assigned = scopedAssignments.stream()
                            .anyMatch(a -> a.isActive()
                                    && a.getTeacher().getId().equals(acc.matched.teacherId())
                                    && a.getSubject().getId().equals(sub.getId()));
                    if (!assigned) {
                        missingAssigns.add(code);
                    }
                }
            } else if (!acc.candidates.isEmpty()) {
                status = "AMBIGUOUS";
                matchType = "AMBIGUOUS";
            } else {
                status = "MISSING";
                matchType = "NOT_FOUND";
            }

            String cleaned = TimetableDatabaseMatcher.stripHonorific(acc.displayName);
            String[] nameParts = cleaned.isBlank() ? new String[0] : cleaned.split("\\s+");
            String firstName = nameParts.length > 0 ? nameParts[0] : "";
            String lastName = nameParts.length > 1
                    ? String.join(" ", java.util.Arrays.copyOfRange(nameParts, 1, nameParts.length))
                    : "";

            out.add(new TimetableFacultyStatusDto(
                    acc.displayName,
                    new ArrayList<>(acc.tokens),
                    src,
                    new ArrayList<>(acc.subjectCodes),
                    acc.occurrenceCount,
                    status,
                    matchType,
                    matchedTeacherId,
                    matchedFacultyId,
                    matchedFullName,
                    accountStatus,
                    acc.candidates,
                    missingAssigns,
                    acc.joint,
                    firstName,
                    lastName,
                    deptCode
            ));
        }
        return out;
    }

    private void registerFacultyToken(
            Map<String, FacultyStatusAcc> accMap,
            String token,
            String subjectCode,
            SubjectEntity sub,
            boolean fromGrid,
            boolean fromLegend,
            boolean joint,
            UUID deptId,
            List<TeacherEntity> activeTeachers,
            List<FacultyAssignmentEntity> scopedAssignments
    ) {
        List<MatchedTeacherCandidateDto> candidates = matcher.findExistingTeacherCandidates(
                token, deptId, sub != null ? sub.getId() : null, activeTeachers, scopedAssignments);
        MatchedTeacherCandidateDto best = candidates.size() == 1
                && ("EXACT_ID".equals(candidates.get(0).matchType())
                    || "ALIAS".equals(candidates.get(0).matchType())
                    || "EXACT_NAME".equals(candidates.get(0).matchType())
                    || "UNIQUE_INITIALS".equals(candidates.get(0).matchType())
                    || "UNIQUE_INITIAL_ORDER".equals(candidates.get(0).matchType()))
                ? candidates.get(0)
                : null;

        String key = best != null
                ? "TEACHER:" + best.teacherId()
                : "RAW:" + TimetableDatabaseMatcher.normalize(TimetableDatabaseMatcher.stripHonorific(token));
        FacultyStatusAcc acc = accMap.computeIfAbsent(key, k -> new FacultyStatusAcc(token.trim()));
        if (token.trim().length() > acc.displayName.length()) {
            acc.displayName = token.trim();
        }
        acc.tokens.add(token.trim());
        if (fromGrid) {
            acc.inGrid = true;
            acc.occurrenceCount++;
        }
        if (fromLegend) {
            acc.inLegend = true;
        }
        if (joint) acc.joint = true;
        if (subjectCode != null && !subjectCode.isBlank()) {
            acc.subjectCodes.add(subjectCode.trim().toUpperCase(Locale.ROOT));
        }
        if (best != null && acc.matched == null) {
            acc.matched = best;
            acc.bestMatchType = best.matchType();
            acc.candidates = List.of();
        } else if (acc.matched == null && !candidates.isEmpty() && acc.candidates.isEmpty()) {
            acc.candidates = candidates;
        }
    }

    private String csvEsc(String val) {
        if (val == null) return "";
        String escaped = val.replace("\"", "\"\"");
        return escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")
                ? "\"" + escaped + "\"" : escaped;
    }

    private static final class FacultyStatusAcc {
        String displayName;
        final Set<String> tokens = new LinkedHashSet<>();
        final Set<String> subjectCodes = new LinkedHashSet<>();
        boolean inGrid;
        boolean inLegend;
        boolean joint;
        int occurrenceCount;
        MatchedTeacherCandidateDto matched;
        String bestMatchType;
        List<MatchedTeacherCandidateDto> candidates = List.of();

        FacultyStatusAcc(String displayName) {
            this.displayName = displayName;
        }
    }

    private void classifyAdminEntries(
            List<TimetableImportEntryEntity> existingEntries,
            ExtractionOutput freshExtraction,
            boolean useFresh,
            DocumentInsights insights,
            DocumentLegend legend,
            Map<UUID, PeriodConfigurationEntity> periodById,
            Set<UUID> staleAdminIds,
            Set<UUID> validAdminIds,
            List<AutoReplacedEntryDiffDto> diffs
    ) {
        int headerTeachingCount = insights != null
                ? (int) insights.headerPeriods().stream().filter(p -> p.periodType() == PeriodType.TEACHING).count()
                : 0;
        Map<String, Integer> slotCounts = new HashMap<>();
        for (TimetableImportEntryEntity e : existingEntries) {
            if (e.isBreakSlot() || e.getDayOfWeek() == null || e.getPeriodId() == null) continue;
            slotCounts.merge(e.getDayOfWeek().name() + ":" + e.getPeriodId(), 1, Integer::sum);
        }

        Map<String, RawSlotCandidate> freshByDayStart = new HashMap<>();
        Map<String, RawSlotCandidate> freshByDayPeriod = new HashMap<>();
        if (freshExtraction != null) {
            for (RawSlotCandidate fs : freshExtraction.slots()) {
                if (fs.breakSlot() || fs.parsedDay() == null) continue;
                if (fs.parsedStartTime() != null) {
                    freshByDayStart.putIfAbsent(fs.parsedDay().name() + "@" + fs.parsedStartTime(), fs);
                }
                if (fs.rawPeriodText() != null) {
                    freshByDayPeriod.putIfAbsent(
                            fs.parsedDay().name() + ":" + TimetableDatabaseMatcher.normalize(fs.rawPeriodText()), fs);
                }
            }
        }

        for (TimetableImportEntryEntity e : existingEntries) {
            if (e.isBreakSlot()) continue;
            LocalTime[] parsed = e.getRawTimeText() != null ? TimetableTextParser.parseTimeRange(e.getRawTimeText()) : null;
            RawSlotCandidate freshMatch = null;
            if (e.getDayOfWeek() != null && parsed != null) {
                freshMatch = freshByDayStart.get(e.getDayOfWeek().name() + "@" + parsed[0]);
            }
            if (freshMatch == null && e.getDayOfWeek() != null && e.getRawPeriodText() != null) {
                freshMatch = freshByDayPeriod.get(e.getDayOfWeek().name() + ":" + TimetableDatabaseMatcher.normalize(e.getRawPeriodText()));
            }

            List<String> staleReasons = new ArrayList<>();
            if (e.getMatchStatus() == ImportMatchStatus.CONFLICT) {
                staleReasons.add("Conflicting duplicate slot");
            } else if (e.getDayOfWeek() != null && e.getPeriodId() != null
                    && slotCounts.getOrDefault(e.getDayOfWeek().name() + ":" + e.getPeriodId(), 0) > 1) {
                staleReasons.add("Shares the same period with another entry");
            }
            if (parsed != null && (!parsed[0].equals(e.getStartTime()) || !parsed[1].equals(e.getEndTime()))) {
                staleReasons.add("Shifted time (" + fmtTime(e.getStartTime()) + "–" + fmtTime(e.getEndTime())
                        + " vs " + fmtTime(parsed[0]) + "–" + fmtTime(parsed[1]) + ")");
            }
            if (parsed != null && e.getPeriodId() != null) {
                PeriodConfigurationEntity cfg = periodById.get(e.getPeriodId());
                if (cfg != null && !cfg.getStartTime().equals(parsed[0])) {
                    staleReasons.add("Mapped to wrong period (" + cfg.getLabel() + " "
                            + fmtTime(cfg.getStartTime()) + " vs " + fmtTime(parsed[0]) + ")");
                }
            }
            if (e.getRawTimeText() == null || e.getRawTimeText().isBlank()) {
                staleReasons.add("Missing extracted timing");
            }
            if (headerTeachingCount > 0 && e.getRawPeriodText() != null) {
                Integer pNum = TimetableTextParser.parsePeriodNumber(e.getRawPeriodText());
                if (pNum != null && pNum > headerTeachingCount) {
                    staleReasons.add("Period " + e.getRawPeriodText() + " exceeds header P1–P" + headerTeachingCount);
                }
            }
            if (freshMatch != null && legend != null && !legend.entries().isEmpty() && e.getRawSubjectText() != null) {
                LegendEntry freshLeg = legendParser.resolveCellText(freshMatch.rawSubjectText(), legend);
                LegendEntry oldLeg = legendParser.resolveCellText(e.getRawSubjectText(), legend);
                if (freshLeg != null && oldLeg != null
                        && !TimetableDatabaseMatcher.normalize(freshLeg.courseCode())
                                .equals(TimetableDatabaseMatcher.normalize(oldLeg.courseCode()))) {
                    staleReasons.add("Subject mismatch vs document (" + oldLeg.courseCode() + " vs " + freshLeg.courseCode() + ")");
                }
            }

            if (e.isResolvedByAdmin()) {
                boolean incompleteMapping = e.getDayOfWeek() == null
                        || e.getPeriodId() == null
                        || e.getSubjectId() == null
                        || e.getClassroomId() == null
                        || (e.getFacultyAssignmentId() == null && !e.isFacultyExemptConfirmed());
                if (incompleteMapping) {
                    staleReasons.add("Incomplete database mapping on admin-flagged row");
                }
                if (!staleReasons.isEmpty()) {
                    staleAdminIds.add(e.getId());
                    diffs.add(new AutoReplacedEntryDiffDto(
                            e.getId(), e.getRowIndex(), e.getDayOfWeek(),
                            e.getRawPeriodText(),
                            e.getStartTime() != null ? fmtTime(e.getStartTime()) + "–" + fmtTime(e.getEndTime()) : e.getRawTimeText(),
                            e.getRawSubjectText(),
                            e.getMatchStatus().name(),
                            true,
                            freshMatch != null ? freshMatch.rawPeriodText() : null,
                            freshMatch != null && freshMatch.parsedStartTime() != null
                                    ? fmtTime(freshMatch.parsedStartTime()) + "–" + fmtTime(freshMatch.parsedEndTime())
                                    : null,
                            freshMatch != null ? freshMatch.rawSubjectText() : null,
                            freshMatch != null ? freshMatch.rawFacultyText() : null,
                            "REPLACE_STALE",
                            String.join("; ", staleReasons)
                    ));
                } else {
                    validAdminIds.add(e.getId());
                    diffs.add(new AutoReplacedEntryDiffDto(
                            e.getId(), e.getRowIndex(), e.getDayOfWeek(),
                            e.getRawPeriodText(),
                            e.getStartTime() != null ? fmtTime(e.getStartTime()) + "–" + fmtTime(e.getEndTime()) : e.getRawTimeText(),
                            e.getRawSubjectText(),
                            e.getMatchStatus().name(),
                            true,
                            e.getRawPeriodText(),
                            e.getStartTime() != null ? fmtTime(e.getStartTime()) + "–" + fmtTime(e.getEndTime()) : e.getRawTimeText(),
                            e.getRawSubjectText(),
                            e.getRawFacultyText(),
                            "PRESERVE_VALID",
                            "Valid non-conflicting administrator override; preserved."
                    ));
                }
            } else if (useFresh && !staleReasons.isEmpty()) {
                diffs.add(new AutoReplacedEntryDiffDto(
                        e.getId(), e.getRowIndex(), e.getDayOfWeek(),
                        e.getRawPeriodText(),
                        e.getStartTime() != null ? fmtTime(e.getStartTime()) + "–" + fmtTime(e.getEndTime()) : e.getRawTimeText(),
                        e.getRawSubjectText(),
                        e.getMatchStatus().name(),
                        false,
                        freshMatch != null ? freshMatch.rawPeriodText() : null,
                        freshMatch != null && freshMatch.parsedStartTime() != null
                                ? fmtTime(freshMatch.parsedStartTime()) + "–" + fmtTime(freshMatch.parsedEndTime())
                                : null,
                        freshMatch != null ? freshMatch.rawSubjectText() : null,
                        freshMatch != null ? freshMatch.rawFacultyText() : null,
                        "REFRESH",
                        String.join("; ", staleReasons)
                ));
            }
        }
    }

    private boolean isAbbreviationPlaceholderName(SubjectEntity sub, LegendEntry leg) {
        if (sub.getName() == null || leg.courseName() == null || leg.courseName().isBlank()) return false;
        String trimmed = sub.getName().trim();
        String normSub = TimetableDatabaseMatcher.normalize(trimmed);
        String normLeg = TimetableDatabaseMatcher.normalize(leg.courseName());
        if (normSub.isBlank() || normSub.equals(normLeg)) return false;
        if (normSub.equals(TimetableDatabaseMatcher.normalize(sub.getCode().value()))) return true;
        if (trimmed.length() <= 6) {
            String fullAcro = TimetableDatabaseMatcher.acronymOf(leg.courseName());
            StringBuilder contentAcro = new StringBuilder();
            for (String w : leg.courseName().replaceAll("[^A-Za-z0-9 ]", " ").trim().split("\\s+")) {
                if (w.isBlank()) continue;
                String u = w.toUpperCase(Locale.ROOT);
                if (!u.equals("AND") && !u.equals("OF") && !u.equals("WITH") && !u.equals("FOR") && !u.equals("TO")) {
                    contentAcro.append(u.charAt(0));
                }
            }
            if (normSub.equals(fullAcro) || normSub.equals(contentAcro.toString())) return true;
            if (leg.courseName().toUpperCase(Locale.ROOT).contains("(" + normSub + ")")) return true;
        }
        return false;
    }

    private String fmtTime(LocalTime t) {
        return t == null ? "?" : String.format("%02d:%02d", t.getHour(), t.getMinute());
    }

    private List<PlannedSlot> buildPlannedSlots(
            List<TimetableImportEntryEntity> existingEntries,
            ExtractionOutput freshExtraction,
            boolean useFresh,
            DocumentLegend legend
    ) {
        List<PlannedSlot> out = new ArrayList<>();
        if (useFresh && freshExtraction != null) {
            for (RawSlotCandidate s : freshExtraction.slots()) {
                LegendEntry leg = !s.breakSlot() ? legendParser.resolveCellText(s.rawSubjectText(), legend) : null;
                String code = leg != null ? leg.courseCode() : (looksLikeCode(s.rawSubjectText()) ? s.rawSubjectText() : null);
                ClassType ct = s.breakSlot() ? ClassType.LECTURE
                        : TimetableDatabaseMatcher.parseClassType(s.rawClassTypeText(), s.rawSubjectText(), s.spanPeriods());
                out.add(new PlannedSlot(null, s.rawSubjectText(), code, s.rawFacultyText(), s.rawRoomText(),
                        ct, s.breakSlot(), Math.max(1, s.spanPeriods())));
            }
        } else {
            for (TimetableImportEntryEntity e : existingEntries) {
                LegendEntry leg = !e.isBreakSlot() ? legendParser.resolveCellText(e.getRawSubjectText(), legend) : null;
                String code = leg != null ? leg.courseCode() : (looksLikeCode(e.getRawSubjectText()) ? e.getRawSubjectText() : null);
                ClassType ct = e.getClassType() != null ? e.getClassType()
                        : TimetableDatabaseMatcher.parseClassType(e.getRawClassTypeText(), e.getRawSubjectText(), e.getSpanPeriods());
                out.add(new PlannedSlot(e.getId(), e.getRawSubjectText(), code, e.getRawFacultyText(), e.getRawRoomText(),
                        ct, e.isBreakSlot(), Math.max(1, e.getSpanPeriods())));
            }
        }
        return out;
    }

    private boolean detectStructuralCorruption(List<TimetableImportEntryEntity> entries, DocumentInsights insights) {
        if (entries.isEmpty()) return true;
        int headerTeachingCount = insights != null
                ? (int) insights.headerPeriods().stream().filter(p -> p.periodType() == PeriodType.TEACHING).count()
                : 0;
        Map<String, Integer> slotCounts = new HashMap<>();
        for (TimetableImportEntryEntity e : entries) {
            if (e.isBreakSlot()) continue;
            if (e.getMatchStatus() == ImportMatchStatus.CONFLICT) return true;
            if (e.getDayOfWeek() != null && e.getPeriodId() != null) {
                int cnt = slotCounts.merge(e.getDayOfWeek().name() + ":" + e.getPeriodId(), 1, Integer::sum);
                if (cnt > 1) return true;
            }
            if (e.getRawTimeText() == null || e.getRawTimeText().isBlank()) return true;
            LocalTime[] parsed = TimetableTextParser.parseTimeRange(e.getRawTimeText());
            if (parsed != null && (!parsed[0].equals(e.getStartTime()) || !parsed[1].equals(e.getEndTime()))) {
                return true;
            }
            if (headerTeachingCount > 0 && e.getRawPeriodText() != null) {
                Integer pNum = TimetableTextParser.parsePeriodNumber(e.getRawPeriodText());
                if (pNum != null && pNum > headerTeachingCount) return true;
            }
        }
        return false;
    }

    private void appendAssignmentContextBlockers(
            TimetableImportJobEntity job,
            List<TimetableImportEntryEntity> entries,
            List<AutoResolveBlockerDto> out
    ) {
        Set<UUID> allAssignIds = new LinkedHashSet<>();
        Set<UUID> allSubjIds = new LinkedHashSet<>();
        for (TimetableImportEntryEntity e : entries) {
            if (e.isBreakSlot() || e.isFacultyExemptConfirmed()) continue;
            if (e.getFacultyAssignmentId() != null) allAssignIds.add(e.getFacultyAssignmentId());
            allAssignIds.addAll(TimetableDatabaseMatcher.readUuidList(e.getAdditionalFacultyAssignmentIdsJson()));
            if (e.getSubjectId() != null) allSubjIds.add(e.getSubjectId());
        }
        if (allAssignIds.isEmpty()) return;

        Map<UUID, FacultyAssignmentEntity> faById = new HashMap<>();
        for (FacultyAssignmentEntity fa : assignmentRepository.findAllById(allAssignIds)) {
            faById.put(fa.getId(), fa);
        }
        Map<UUID, SubjectEntity> subjById = new HashMap<>();
        if (!allSubjIds.isEmpty()) {
            for (SubjectEntity s : subjectRepository.findAllById(allSubjIds)) subjById.put(s.getId(), s);
        }
        AcademicYearEntity jobYr = job.getAcademicYearId() != null
                ? yearRepository.findById(job.getAcademicYearId()).orElse(null) : null;
        SectionEntity jobSec = job.getSectionId() != null
                ? sectionRepository.findById(job.getSectionId()).orElse(null) : null;
        String yrLabel = jobYr != null ? jobYr.getYearLabel() : null;
        String secLabel = jobSec != null
                ? jobSec.getDepartment().getCode().value() + " Sem " + jobSec.getSemester().getSemesterNumber()
                    + " Sec " + jobSec.getSectionName()
                : null;
        Set<String> seenKeys = new LinkedHashSet<>();
        for (TimetableImportEntryEntity e : entries) {
            if (e.isBreakSlot() || e.isFacultyExemptConfirmed()) continue;
            List<UUID> ids = new ArrayList<>();
            if (e.getFacultyAssignmentId() != null) ids.add(e.getFacultyAssignmentId());
            ids.addAll(TimetableDatabaseMatcher.readUuidList(e.getAdditionalFacultyAssignmentIdsJson()));
            if (ids.isEmpty()) continue;
            SubjectEntity sub = e.getSubjectId() != null ? subjById.get(e.getSubjectId()) : null;
            String subCode = sub != null ? sub.getCode().value() : (e.getRawSubjectText() != null ? e.getRawSubjectText() : "?");
            String slotLabel = (e.getDayOfWeek() != null ? e.getDayOfWeek().name() : "?")
                    + " " + (e.getRawPeriodText() != null ? e.getRawPeriodText() : "?")
                    + " (" + subCode + ")";
            Set<UUID> seenTeachers = new LinkedHashSet<>();
            for (UUID faId : ids) {
                FacultyAssignmentEntity fa = faById.get(faId);
                List<String> errs = TimetableDatabaseMatcher.validateFacultyAssignmentForContext(
                        fa, e.getSubjectId(), subCode,
                        job.getSectionId(), secLabel,
                        job.getAcademicYearId(), yrLabel,
                        job.getEffectiveFrom(), job.getEffectiveTo(),
                        slotLabel
                );
                if (fa != null && !seenTeachers.add(fa.getTeacher().getId())) {
                    errs.add(slotLabel + ": Faculty " + fa.getTeacher().getFacultyId().value()
                            + " is assigned more than once on the same slot.");
                }
                for (String msg : errs) {
                    if (seenKeys.add(e.getId() + ":" + msg)) {
                        out.add(new AutoResolveBlockerDto("FACULTY_ASSIGNMENT", slotLabel, msg, List.of(e.getId())));
                    }
                }
            }
        }
    }

    private List<AutoResolveBlockerDto> collectRemainingBlockers(ImportJobDetailDto detail) {
        List<AutoResolveBlockerDto> out = new ArrayList<>();
        if (detail.job().academicYearId() != null) {
            AcademicYearEntity yr = yearRepository.findById(detail.job().academicYearId()).orElse(null);
            if (yr != null) {
                try {
                    com.smartcampus.timetable.service.TimetableManagementService
                            .validateDatesWithinAcademicPeriod(detail.job().effectiveFrom(), detail.job().effectiveTo(), yr);
                } catch (ResponseStatusException ex) {
                    out.add(new AutoResolveBlockerDto(
                            "DATE",
                            "Effective Dates",
                            ex.getReason() != null ? ex.getReason() : "Stored effective dates are outside the selected academic year.",
                            List.of()
                    ));
                }
            }
        }
        var rs = detail.resolutionSummary();
        if (rs == null) return out;
        rs.subjectTimingIssues().forEach(s -> out.add(new AutoResolveBlockerDto(
                "SUBJECT", s.subjectCode(), "Subject name is still a timing: " + s.currentName(), List.of())));
        rs.missingSubjects().forEach(m -> out.add(new AutoResolveBlockerDto(
                "SUBJECT", m.rawValue(), "Unresolved subject (" + m.occurrenceCount() + " slot(s)).", m.affectedEntryIds())));
        rs.missingFaculty().forEach(f -> out.add(new AutoResolveBlockerDto(
                "FACULTY", f.rawValue(), "Unresolved faculty (" + f.occurrenceCount() + " slot(s)).", f.affectedEntryIds())));
        rs.missingPeriods().forEach(p -> out.add(new AutoResolveBlockerDto(
                "PERIOD", p.rawValue(), "Unresolved period (" + p.occurrenceCount() + " slot(s)).", p.affectedEntryIds())));
        rs.activitiesWithoutFaculty().stream().filter(a -> !a.allowWithoutFaculty()).forEach(a ->
                out.add(new AutoResolveBlockerDto("ACTIVITY", a.subjectLabel(),
                        "Policy requires faculty for " + a.classType() + ".", a.affectedEntryIds())));
        detail.entries().stream().filter(e -> e.matchStatus() == ImportMatchStatus.CONFLICT).forEach(e ->
                out.add(new AutoResolveBlockerDto("CONFLICT",
                        e.dayOfWeek() + " " + e.rawPeriodText() + " " + e.rawSubjectText(),
                        String.join("; ", e.validationErrors()), List.of(e.id()))));

        // Belt-and-suspenders: validate every primary and co-faculty assignment against the entry's full academic context
        Set<UUID> allAssignIds = new LinkedHashSet<>();
        Set<UUID> allSubjIds = new LinkedHashSet<>();
        for (ImportEntryDto e : detail.entries()) {
            if (e.breakSlot() || e.facultyExemptConfirmed()) continue;
            if (e.facultyAssignmentId() != null) allAssignIds.add(e.facultyAssignmentId());
            if (e.additionalFacultyAssignmentIds() != null) allAssignIds.addAll(e.additionalFacultyAssignmentIds());
            if (e.subjectId() != null) allSubjIds.add(e.subjectId());
        }
        if (!allAssignIds.isEmpty()) {
            Map<UUID, FacultyAssignmentEntity> faById = new HashMap<>();
            for (FacultyAssignmentEntity fa : assignmentRepository.findAllById(allAssignIds)) {
                faById.put(fa.getId(), fa);
            }
            Map<UUID, SubjectEntity> subjById = new HashMap<>();
            if (!allSubjIds.isEmpty()) {
                for (SubjectEntity s : subjectRepository.findAllById(allSubjIds)) subjById.put(s.getId(), s);
            }
            AcademicYearEntity jobYr = detail.job().academicYearId() != null
                    ? yearRepository.findById(detail.job().academicYearId()).orElse(null) : null;
            SectionEntity jobSec = detail.job().sectionId() != null
                    ? sectionRepository.findById(detail.job().sectionId()).orElse(null) : null;
            String yrLabel = jobYr != null ? jobYr.getYearLabel() : null;
            String secLabel = jobSec != null
                    ? jobSec.getDepartment().getCode().value() + " Sem " + jobSec.getSemester().getSemesterNumber()
                        + " Sec " + jobSec.getSectionName()
                    : null;
            Set<String> seenKeys = new LinkedHashSet<>();
            for (ImportEntryDto e : detail.entries()) {
                if (e.breakSlot() || e.facultyExemptConfirmed() || e.matchStatus() == ImportMatchStatus.CONFLICT) continue;
                List<UUID> ids = new ArrayList<>();
                if (e.facultyAssignmentId() != null) ids.add(e.facultyAssignmentId());
                if (e.additionalFacultyAssignmentIds() != null) ids.addAll(e.additionalFacultyAssignmentIds());
                if (ids.isEmpty()) continue;
                SubjectEntity sub = e.subjectId() != null ? subjById.get(e.subjectId()) : null;
                String subCode = sub != null ? sub.getCode().value() : (e.rawSubjectText() != null ? e.rawSubjectText() : "?");
                String slotLabel = (e.dayOfWeek() != null ? e.dayOfWeek().name() : "?")
                        + " " + (e.rawPeriodText() != null ? e.rawPeriodText() : "?")
                        + " (" + subCode + ")";
                Set<UUID> seenTeachers = new LinkedHashSet<>();
                for (UUID faId : ids) {
                    FacultyAssignmentEntity fa = faById.get(faId);
                    List<String> errs = TimetableDatabaseMatcher.validateFacultyAssignmentForContext(
                            fa, e.subjectId(), subCode,
                            detail.job().sectionId(), secLabel,
                            detail.job().academicYearId(), yrLabel,
                            detail.job().effectiveFrom(), detail.job().effectiveTo(),
                            slotLabel
                    );
                    if (fa != null && !seenTeachers.add(fa.getTeacher().getId())) {
                        errs.add(slotLabel + ": Faculty " + fa.getTeacher().getFacultyId().value()
                                + " is assigned more than once on the same slot.");
                    }
                    for (String msg : errs) {
                        if (seenKeys.add(e.id() + ":" + msg)) {
                            out.add(new AutoResolveBlockerDto("FACULTY_ASSIGNMENT", slotLabel, msg, List.of(e.id())));
                        }
                    }
                }
            }
        }
        return out;
    }

    private List<String> collectRawAliasesForCode(List<PlannedSlot> slots, String code) {
        Set<String> aliases = new LinkedHashSet<>();
        String normCode = TimetableDatabaseMatcher.normalize(code);
        for (PlannedSlot s : slots) {
            if (s.breakSlot || s.resolvedCode == null || s.rawSubjectText == null) continue;
            if (TimetableDatabaseMatcher.normalize(s.resolvedCode).equals(normCode)) {
                String normRaw = TimetableDatabaseMatcher.normalize(s.rawSubjectText);
                if (!normRaw.equals(normCode) && !TimetableTextParser.looksLikeTimeRange(s.rawSubjectText)) {
                    aliases.add(s.rawSubjectText.trim());
                }
            }
        }
        return new ArrayList<>(aliases);
    }

    private boolean saveAliasIfAbsent(
            TimetableAliasType type,
            String rawAlias,
            UUID targetId,
            String targetLabel,
            UUID departmentId,
            String createdBy,
            Instant now
    ) {
        if (rawAlias == null || rawAlias.isBlank()) return false;
        if (type == TimetableAliasType.FACULTY && TimetableTextParser.isPlaceholderFacultyLabel(rawAlias)) return false;
        String norm = TimetableDatabaseMatcher.normalize(rawAlias);
        if (norm.isBlank()) return false;
        boolean exists = departmentId != null
                ? aliasRepository.findByAliasTypeAndNormalizedAliasAndDepartmentIdAndActiveTrue(type, norm, departmentId).isPresent()
                : aliasRepository.findByAliasTypeAndNormalizedAliasAndDepartmentIdIsNullAndActiveTrue(type, norm).isPresent();
        if (!exists) {
            aliasRepository.save(new TimetableAliasEntity(
                    UUID.randomUUID(), type, rawAlias.trim(), norm, targetId, targetLabel, departmentId, createdBy, now));
            return true;
        }
        return false;
    }

    private String activitySubjectCode(ClassType ct, String rawLabel) {
        return switch (ct) {
            case TUTORIAL -> "ACTTUTORIAL";
            case COUNSELING -> "ACTCOUNSEL";
            case DEPARTMENT_ACTIVITY -> "ACTDEPTACT";
            case COMMUNITY_PROJECT -> "ACTCOMMPRJ";
            default -> {
                String cleaned = TimetableDatabaseMatcher.normalize(rawLabel);
                String code = "ACT" + (cleaned.isEmpty() ? "ITEM" : cleaned);
                yield code.length() > 12 ? code.substring(0, 12) : code;
            }
        };
    }

    private String friendlyActivityName(ClassType ct, String rawLabel) {
        return switch (ct) {
            case TUTORIAL -> "Tutorial";
            case COUNSELING -> "Counseling";
            case DEPARTMENT_ACTIVITY -> "Department Activity";
            case COMMUNITY_PROJECT -> "Community Project";
            default -> rawLabel;
        };
    }

    private boolean looksLikeCode(String raw) {
        if (raw == null) return false;
        String c = raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
        return c.matches(".*\\d.*") && c.matches("[A-Z0-9-]{3,16}");
    }

    private Map<ClassType, TimetableActivityPolicyEntity> loadPolicyMap() {
        Map<ClassType, TimetableActivityPolicyEntity> map = new EnumMap<>(ClassType.class);
        for (TimetableActivityPolicyEntity p : activityPolicyRepository.findAll()) {
            map.put(p.getClassType(), p);
        }
        return map;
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

    private record PlannedSlot(
            UUID entryId,
            String rawSubjectText,
            String resolvedCode,
            String rawFacultyText,
            String rawRoomText,
            ClassType classType,
            boolean breakSlot,
            int spanPeriods
    ) {}

    private static final class AutoAssignmentAcc {
        final String subjectCode;
        final String token;
        boolean joint;
        int occurrenceCount;
        final List<UUID> entryIds = new ArrayList<>();

        AutoAssignmentAcc(String subjectCode, String token, boolean joint) {
            this.subjectCode = subjectCode;
            this.token = token;
            this.joint = joint;
        }
    }
}
