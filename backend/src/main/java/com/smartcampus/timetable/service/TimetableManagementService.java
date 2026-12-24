package com.smartcampus.timetable.service;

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
import com.smartcampus.timetable.domain.TimetableStatus;
import com.smartcampus.timetable.dto.TimetableDtos.CreateTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.PeriodDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableConflictDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableDetailDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableEntryDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableOverviewDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableSummaryDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableValidationResultDto;
import com.smartcampus.timetable.dto.TimetableDtos.UploadBatchDto;
import com.smartcampus.timetable.dto.TimetableDtos.UpsertEntryRequest;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableUploadBatchJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableVersionJpaRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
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
    private final ClassroomJpaRepository classroomRepository;
    private final PeriodConfigurationJpaRepository periodRepository;
    private final TimetableUploadBatchJpaRepository batchRepository;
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
            ClassroomJpaRepository classroomRepository,
            PeriodConfigurationJpaRepository periodRepository,
            TimetableUploadBatchJpaRepository batchRepository,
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
        this.classroomRepository = classroomRepository;
        this.periodRepository = periodRepository;
        this.batchRepository = batchRepository;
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
        TimetableVersionEntity saved = versionRepository.save(new TimetableVersionEntity(
                UUID.randomUUID(), year, sem, dept, sec, nextVersion,
                req.effectiveFrom(), req.effectiveTo(), TimetableStatus.DRAFT, adminIdentifier
        ));

        int copied = 0;
        if (req.copyFromVersionId() != null) {
            List<TimetableEntryEntity> sourceEntries =
                    entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(req.copyFromVersionId());
            for (TimetableEntryEntity src : sourceEntries) {
                entryRepository.save(new TimetableEntryEntity(
                        UUID.randomUUID(), saved, src.getDayOfWeek(), src.getPeriod(),
                        src.getStartTime(), src.getEndTime(), src.getSubject(),
                        src.getFacultyAssignment(), src.getClassroom(), src.getClassType(), src.getNotes()
                ));
                copied++;
            }
        }

        auditService.record(adminIdentifier, saved.getId(), "TIMETABLE_DRAFT_CREATED", "SUCCESS",
                dept.getCode().value() + " Sem " + sem.getSemesterNumber() + " Sec " + sec.getSectionName() + " v" + nextVersion);
        return toSummary(saved, copied);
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

    @Transactional
    public TimetableEntryDto addEntry(UUID versionId, UpsertEntryRequest req, String adminIdentifier) {
        TimetableVersionEntity version = requireEditableDraft(versionId);
        PeriodConfigurationEntity period = periodRepository.findById(req.periodId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Period not found"));
        SubjectEntity subject = subjectRepository.findById(req.subjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subject not found"));
        FacultyAssignmentEntity assignment = assignmentRepository.findById(req.facultyAssignmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faculty assignment not found"));
        ClassroomEntity classroom = classroomRepository.findById(req.classroomId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Classroom not found"));

        if (entryRepository.existsByTimetableVersionIdAndDayOfWeekAndPeriodId(versionId, req.dayOfWeek(), period.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This timetable draft already has an entry for " + req.dayOfWeek() + " period " + period.getPeriodNumber());
        }

        List<TimetableConflictDto> conflicts = conflictService.validateCandidateEntry(
                version, null, req.dayOfWeek(), period, assignment, classroom);
        if (!conflicts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflicts.get(0).message());
        }

        TimetableEntryEntity saved = entryRepository.save(new TimetableEntryEntity(
                UUID.randomUUID(), version, req.dayOfWeek(), period,
                period.getStartTime(), period.getEndTime(), subject, assignment,
                classroom, req.classType(), req.notes()
        ));
        auditService.record(adminIdentifier, versionId, "TIMETABLE_ENTRY_ADDED", "SUCCESS",
                req.dayOfWeek() + " P" + period.getPeriodNumber() + " " + subject.getCode().value());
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
        FacultyAssignmentEntity assignment = assignmentRepository.findById(req.facultyAssignmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faculty assignment not found"));
        ClassroomEntity classroom = classroomRepository.findById(req.classroomId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Classroom not found"));

        List<TimetableConflictDto> conflicts = conflictService.validateCandidateEntry(
                version, entryId, req.dayOfWeek(), period, assignment, classroom);
        if (!conflicts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflicts.get(0).message());
        }

        entry.updateSlot(req.dayOfWeek(), period, subject, assignment, classroom, req.classType(), req.notes());
        TimetableEntryEntity saved = entryRepository.save(entry);
        auditService.record(adminIdentifier, versionId, "TIMETABLE_ENTRY_UPDATED", "SUCCESS", entryId.toString());
        return toEntryDto(saved);
    }

    @Transactional
    public void deleteEntry(UUID versionId, UUID entryId, String adminIdentifier) {
        requireEditableDraft(versionId);
        TimetableEntryEntity entry = entryRepository.findById(entryId)
                .filter(e -> e.getTimetableVersion().getId().equals(versionId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable entry not found"));
        entryRepository.delete(entry);
        auditService.record(adminIdentifier, versionId, "TIMETABLE_ENTRY_DELETED", "SUCCESS", entryId.toString());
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
        TimetableVersionEntity version = versionRepository.findByIdForUpdate(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
        if (version.getStatus() != TimetableStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only DRAFT timetables can be published");
        }

        List<TimetableEntryEntity> entries = entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(versionId);
        if (entries.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot publish an empty timetable draft");
        }

        List<TimetableVersionEntity> overlappingPublished = versionRepository.findOverlappingPublishedForSection(
                version.getSection().getId(), version.getEffectiveFrom(), version.getEffectiveTo(), version.getId());
        if (!overlappingPublished.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Another published timetable version (v" + overlappingPublished.get(0).getVersionNumber()
                            + ") already covers these effective dates for this section");
        }

        List<TimetableConflictDto> conflicts = conflictService.validateVersion(version, entries);
        if (!conflicts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, conflicts.get(0).message());
        }

        version.publish(adminIdentifier, clock.instant());
        TimetableVersionEntity saved = versionRepository.save(version);
        eventPublisher.publishTimetablePublished(saved, entries);
        auditService.record(adminIdentifier, versionId, "TIMETABLE_PUBLISHED", "SUCCESS",
                "v" + saved.getVersionNumber() + " (" + entries.size() + " classes)");
        return toSummary(saved, entries.size());
    }

    private TimetableVersionEntity requireEditableDraft(UUID versionId) {
        TimetableVersionEntity version = versionRepository.findWithContextById(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable not found"));
        if (version.getStatus() != TimetableStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Published or archived timetables cannot be modified directly; create a new draft version");
        }
        return version;
    }

    private void validateDatesWithinAcademicPeriod(LocalDate from, LocalDate to, AcademicYearEntity year) {
        if (year.getPeriod() != null) {
            if (from.isBefore(year.getPeriod().getStartDate()) || to.isAfter(year.getPeriod().getEndDate())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Effective dates must fall within academic year " + year.getYearLabel()
                                + " (" + year.getPeriod().getStartDate() + " to " + year.getPeriod().getEndDate() + ")");
            }
        }
    }

    public TimetableSummaryDto toSummary(TimetableVersionEntity v, int entryCount) {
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
                entryCount
        );
    }

    public TimetableEntryDto toEntryDto(TimetableEntryEntity e) {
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
                e.getFacultyAssignment().getId(),
                e.getFacultyAssignment().getTeacher().getFacultyId().value(),
                e.getFacultyAssignment().getTeacher().getFirstName() + " " + e.getFacultyAssignment().getTeacher().getLastName(),
                e.getClassroom().getId(),
                e.getClassroom().getRoomCode(),
                e.getClassroom().getRoomName(),
                e.getClassType(),
                e.getNotes()
        );
    }
}
