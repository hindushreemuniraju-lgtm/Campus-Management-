package com.smartcampus.admin.controller;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.AcademicPeriod;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.persistence.entity.AcademicPeriodEmbeddable;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.timetable.service.importer.TimetableTextParser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrator master-data management for Departments, Academic Years,
 * Semesters, Sections, and Subjects. Prefers deactivation over hard deletion.
 */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAcademicController {

    private final DepartmentJpaRepository departmentRepository;
    private final AcademicYearJpaRepository yearRepository;
    private final SemesterJpaRepository semesterRepository;
    private final SectionJpaRepository sectionRepository;
    private final SubjectJpaRepository subjectRepository;
    private final AuthAuditService auditService;
    private final Clock clock;

    public AdminAcademicController(
            DepartmentJpaRepository departmentRepository,
            AcademicYearJpaRepository yearRepository,
            SemesterJpaRepository semesterRepository,
            SectionJpaRepository sectionRepository,
            SubjectJpaRepository subjectRepository,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.departmentRepository = departmentRepository;
        this.yearRepository = yearRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    // --- DTOs ---
    public record DepartmentDto(UUID id, String code, String name, boolean active) {}
    public record CreateDepartmentRequest(@NotBlank String code, @NotBlank String name) {}
    public record UpdateDepartmentRequest(String name, Boolean active) {}

    public record AcademicYearDto(UUID id, String yearLabel, LocalDate startDate, LocalDate endDate, boolean active) {}
    public record CreateAcademicYearRequest(@NotBlank String yearLabel, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {}
    public record ToggleActiveRequest(@NotNull Boolean active) {}

    public record SemesterDto(UUID id, UUID academicYearId, String yearLabel, int semesterNumber, LocalDate startDate, LocalDate endDate, boolean active) {}
    public record CreateSemesterRequest(@NotNull UUID academicYearId, @Min(1) @Max(12) int semesterNumber, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {}

    public record SectionDto(UUID id, UUID departmentId, String departmentCode, UUID semesterId, int semesterNumber, String sectionName, boolean active) {}
    public record CreateSectionRequest(@NotNull UUID departmentId, @NotNull UUID semesterId, @NotBlank String sectionName) {}

    public record SubjectDto(UUID id, String code, String name, int credits, SubjectType subjectType, boolean active) {}
    public record CreateSubjectRequest(@NotBlank String code, @NotBlank String name, @Min(0) @Max(10) int credits, @NotNull SubjectType subjectType) {}
    public record UpdateSubjectRequest(String name, Integer credits, SubjectType subjectType, Boolean active) {}

    // --- Departments ---
    @GetMapping("/departments")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Page<DepartmentDto>>> listDepartments(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by("code").ascending());
        Page<DepartmentEntity> result = (search == null || search.isBlank())
                ? departmentRepository.findAll(pageable)
                : departmentRepository.findByNameContainingIgnoreCase(search.trim(), pageable);
        return ResponseEntity.ok(ApiResponse.ok(
                result.map(d -> new DepartmentDto(d.getId(), d.getCode().value(), d.getName(), d.isActive())),
                clock.instant()
        ));
    }

    @PostMapping("/departments")
    @Transactional
    public ResponseEntity<?> createDepartment(
            @Valid @RequestBody CreateDepartmentRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        DepartmentCode code = new DepartmentCode(req.code());
        if (departmentRepository.existsByCode(code)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_DEPARTMENT", "Department code already exists", List.of(), clock.instant()));
        }
        DepartmentEntity saved = departmentRepository.save(new DepartmentEntity(UUID.randomUUID(), code, req.name().trim(), true));
        auditService.record(admin.getUsername(), saved.getId(), "DEPARTMENT_CREATED", "SUCCESS", code.value());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(new DepartmentDto(saved.getId(), saved.getCode().value(), saved.getName(), saved.isActive()), clock.instant()));
    }

    @PatchMapping("/departments/{id}")
    @Transactional
    public ResponseEntity<?> updateDepartment(
            @PathVariable UUID id,
            @RequestBody UpdateDepartmentRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        DepartmentEntity dept = departmentRepository.findById(id).orElse(null);
        if (dept == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("NOT_FOUND", "Department not found", List.of(), clock.instant()));
        }
        if (req.name() != null && !req.name().isBlank()) dept.setName(req.name().trim());
        if (req.active() != null) dept.setActive(req.active());
        departmentRepository.save(dept);
        auditService.record(admin.getUsername(), id, "DEPARTMENT_UPDATED", "SUCCESS", dept.getCode().value());
        return ResponseEntity.ok(ApiResponse.ok(new DepartmentDto(dept.getId(), dept.getCode().value(), dept.getName(), dept.isActive()), clock.instant()));
    }

    // --- Academic Years ---
    @GetMapping("/academic-years")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<AcademicYearDto>>> listAcademicYears() {
        List<AcademicYearDto> list = yearRepository.findAll(Sort.by("yearLabel").descending()).stream()
                .map(y -> new AcademicYearDto(y.getId(), y.getYearLabel(), y.getPeriod().getStartDate(), y.getPeriod().getEndDate(), y.isActive()))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list, clock.instant()));
    }

    @PostMapping("/academic-years")
    @Transactional
    public ResponseEntity<?> createAcademicYear(
            @Valid @RequestBody CreateAcademicYearRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        String label = req.yearLabel().trim();
        if (yearRepository.findByYearLabel(label).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_ACADEMIC_YEAR", "Academic year already exists", List.of(), clock.instant()));
        }
        AcademicPeriod period = new AcademicPeriod(req.startDate(), req.endDate());
        AcademicYearEntity saved = yearRepository.save(new AcademicYearEntity(UUID.randomUUID(), label, new AcademicPeriodEmbeddable(period), true));
        auditService.record(admin.getUsername(), saved.getId(), "ACADEMIC_YEAR_CREATED", "SUCCESS", label);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(new AcademicYearDto(saved.getId(), saved.getYearLabel(), saved.getPeriod().getStartDate(), saved.getPeriod().getEndDate(), saved.isActive()), clock.instant()));
    }

    @PatchMapping("/academic-years/{id}")
    @Transactional
    public ResponseEntity<?> toggleAcademicYear(
            @PathVariable UUID id,
            @Valid @RequestBody ToggleActiveRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        AcademicYearEntity entity = yearRepository.findById(id).orElse(null);
        if (entity == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("NOT_FOUND", "Academic year not found", List.of(), clock.instant()));
        }
        entity.setActive(req.active());
        yearRepository.save(entity);
        auditService.record(admin.getUsername(), id, "ACADEMIC_YEAR_UPDATED", "SUCCESS", entity.getYearLabel() + " active=" + req.active());
        return ResponseEntity.ok(ApiResponse.ok(new AcademicYearDto(entity.getId(), entity.getYearLabel(), entity.getPeriod().getStartDate(), entity.getPeriod().getEndDate(), entity.isActive()), clock.instant()));
    }

    // --- Semesters ---
    @GetMapping("/semesters")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<SemesterDto>>> listSemesters() {
        List<SemesterDto> list = semesterRepository.findAll(Sort.by("semesterNumber").ascending()).stream()
                .map(s -> new SemesterDto(s.getId(), s.getAcademicYear().getId(), s.getAcademicYear().getYearLabel(), s.getSemesterNumber(), s.getPeriod().getStartDate(), s.getPeriod().getEndDate(), s.isActive()))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list, clock.instant()));
    }

    @PostMapping("/semesters")
    @Transactional
    public ResponseEntity<?> createSemester(
            @Valid @RequestBody CreateSemesterRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        AcademicYearEntity year = yearRepository.findById(req.academicYearId()).orElse(null);
        if (year == null) {
            return ResponseEntity.badRequest().body(ApiError.of("INVALID_YEAR", "Academic year not found", List.of(), clock.instant()));
        }
        if (semesterRepository.findByAcademicYearIdAndSemesterNumber(year.getId(), (short) req.semesterNumber()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_SEMESTER", "Semester already exists for this academic year", List.of(), clock.instant()));
        }
        AcademicPeriod period = new AcademicPeriod(req.startDate(), req.endDate());
        SemesterEntity saved = semesterRepository.save(new SemesterEntity(UUID.randomUUID(), year, (short) req.semesterNumber(), new AcademicPeriodEmbeddable(period), true));
        auditService.record(admin.getUsername(), saved.getId(), "SEMESTER_CREATED", "SUCCESS", year.getYearLabel() + " Sem " + req.semesterNumber());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(new SemesterDto(saved.getId(), year.getId(), year.getYearLabel(), saved.getSemesterNumber(), saved.getPeriod().getStartDate(), saved.getPeriod().getEndDate(), saved.isActive()), clock.instant()));
    }

    @PatchMapping("/semesters/{id}")
    @Transactional
    public ResponseEntity<?> toggleSemester(
            @PathVariable UUID id,
            @Valid @RequestBody ToggleActiveRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        SemesterEntity sem = semesterRepository.findById(id).orElse(null);
        if (sem == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("NOT_FOUND", "Semester not found", List.of(), clock.instant()));
        }
        sem.setActive(req.active());
        semesterRepository.save(sem);
        auditService.record(admin.getUsername(), id, "SEMESTER_UPDATED", "SUCCESS", "active=" + req.active());
        return ResponseEntity.ok(ApiResponse.ok(new SemesterDto(sem.getId(), sem.getAcademicYear().getId(), sem.getAcademicYear().getYearLabel(), sem.getSemesterNumber(), sem.getPeriod().getStartDate(), sem.getPeriod().getEndDate(), sem.isActive()), clock.instant()));
    }

    // --- Sections ---
    @GetMapping("/sections")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<SectionDto>>> listSections() {
        List<SectionDto> list = sectionRepository.findAll(Sort.by("sectionName").ascending()).stream()
                .map(sec -> new SectionDto(
                        sec.getId(),
                        sec.getDepartment().getId(),
                        sec.getDepartment().getCode().value(),
                        sec.getSemester().getId(),
                        sec.getSemester().getSemesterNumber(),
                        sec.getSectionName(),
                        sec.isActive()))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list, clock.instant()));
    }

    @PostMapping("/sections")
    @Transactional
    public ResponseEntity<?> createSection(
            @Valid @RequestBody CreateSectionRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        DepartmentEntity dept = departmentRepository.findById(req.departmentId()).orElse(null);
        SemesterEntity sem = semesterRepository.findById(req.semesterId()).orElse(null);
        if (dept == null || sem == null) {
            return ResponseEntity.badRequest().body(ApiError.of("INVALID_REFERENCE", "Department or semester not found", List.of(), clock.instant()));
        }
        String normName = req.sectionName().trim().toUpperCase();
        boolean exists = sectionRepository.findByDepartmentIdAndSemesterId(dept.getId(), sem.getId()).stream()
                .anyMatch(s -> s.getSectionName().equalsIgnoreCase(normName));
        if (exists) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_SECTION", "Section already exists in this department and semester", List.of(), clock.instant()));
        }
        SectionEntity saved = sectionRepository.save(new SectionEntity(UUID.randomUUID(), dept, sem, normName, true));
        auditService.record(admin.getUsername(), saved.getId(), "SECTION_CREATED", "SUCCESS", dept.getCode().value() + " Sem " + sem.getSemesterNumber() + "-" + normName);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(new SectionDto(saved.getId(), dept.getId(), dept.getCode().value(), sem.getId(), sem.getSemesterNumber(), saved.getSectionName(), saved.isActive()), clock.instant()));
    }

    @PatchMapping("/sections/{id}")
    @Transactional
    public ResponseEntity<?> toggleSection(
            @PathVariable UUID id,
            @Valid @RequestBody ToggleActiveRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        SectionEntity sec = sectionRepository.findById(id).orElse(null);
        if (sec == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("NOT_FOUND", "Section not found", List.of(), clock.instant()));
        }
        sec.setActive(req.active());
        sectionRepository.save(sec);
        auditService.record(admin.getUsername(), id, "SECTION_UPDATED", "SUCCESS", "active=" + req.active());
        return ResponseEntity.ok(ApiResponse.ok(new SectionDto(sec.getId(), sec.getDepartment().getId(), sec.getDepartment().getCode().value(), sec.getSemester().getId(), sec.getSemester().getSemesterNumber(), sec.getSectionName(), sec.isActive()), clock.instant()));
    }

    // --- Subjects ---
    @GetMapping("/subjects")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Page<SubjectDto>>> listSubjects(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by("code").ascending());
        return ResponseEntity.ok(ApiResponse.ok(
                subjectRepository.findAll(pageable)
                        .map(s -> new SubjectDto(s.getId(), s.getCode().value(), s.getName(), s.getCredits(), s.getSubjectType(), s.isActive())),
                clock.instant()
        ));
    }

    @PostMapping("/subjects")
    @Transactional
    public ResponseEntity<?> createSubject(
            @Valid @RequestBody CreateSubjectRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        SubjectCode code = new SubjectCode(req.code());
        if (TimetableTextParser.looksLikeTimeRange(req.name())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiError.of("INVALID_SUBJECT_NAME", "Subject name cannot be a period timing (e.g. 09:00-09:55).", List.of(), clock.instant()));
        }
        if (subjectRepository.existsByCode(code)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_SUBJECT", "Subject code already exists", List.of(), clock.instant()));
        }
        SubjectEntity saved = subjectRepository.save(new SubjectEntity(UUID.randomUUID(), code, req.name().trim(), (short) req.credits(), req.subjectType(), true));
        auditService.record(admin.getUsername(), saved.getId(), "SUBJECT_CREATED", "SUCCESS", code.value());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(new SubjectDto(saved.getId(), saved.getCode().value(), saved.getName(), saved.getCredits(), saved.getSubjectType(), saved.isActive()), clock.instant()));
    }

    @PatchMapping("/subjects/{id}")
    @Transactional
    public ResponseEntity<?> updateSubject(
            @PathVariable UUID id,
            @RequestBody UpdateSubjectRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        SubjectEntity sub = subjectRepository.findById(id).orElse(null);
        if (sub == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("NOT_FOUND", "Subject not found", List.of(), clock.instant()));
        }
        if (req.name() != null && !req.name().isBlank()) {
            if (TimetableTextParser.looksLikeTimeRange(req.name())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ApiError.of("INVALID_SUBJECT_NAME", "Subject name cannot be a period timing (e.g. 09:00-09:55).", List.of(), clock.instant()));
            }
            sub.setName(req.name().trim());
        }
        if (req.credits() != null && req.credits() >= 0 && req.credits() <= 10) sub.setCredits(req.credits().shortValue());
        if (req.subjectType() != null) sub.setSubjectType(req.subjectType());
        if (req.active() != null) sub.setActive(req.active());
        subjectRepository.save(sub);
        auditService.record(admin.getUsername(), id, "SUBJECT_UPDATED", "SUCCESS", sub.getCode().value());
        return ResponseEntity.ok(ApiResponse.ok(new SubjectDto(sub.getId(), sub.getCode().value(), sub.getName(), sub.getCredits(), sub.getSubjectType(), sub.isActive()), clock.instant()));
    }
}
