package com.smartcampus.admin.controller;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import jakarta.validation.Valid;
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
 * Administrator faculty-to-subject-and-section assignment management.
 */
@RestController
@RequestMapping("/api/v1/admin/faculty-assignments")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAssignmentController {

    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final TeacherJpaRepository teacherRepository;
    private final SubjectJpaRepository subjectRepository;
    private final SectionJpaRepository sectionRepository;
    private final AuthAuditService auditService;
    private final Clock clock;

    public AdminAssignmentController(
            FacultyAssignmentJpaRepository assignmentRepository,
            TeacherJpaRepository teacherRepository,
            SubjectJpaRepository subjectRepository,
            SectionJpaRepository sectionRepository,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.assignmentRepository = assignmentRepository;
        this.teacherRepository = teacherRepository;
        this.subjectRepository = subjectRepository;
        this.sectionRepository = sectionRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record FacultyAssignmentDto(
            UUID id,
            UUID teacherId,
            String facultyId,
            String teacherName,
            UUID subjectId,
            String subjectCode,
            String subjectName,
            String departmentCode,
            String academicYearLabel,
            int semesterNumber,
            UUID sectionId,
            String sectionName,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            boolean active
    ) {}

    public record CreateAssignmentRequest(
            @NotNull UUID teacherId,
            @NotNull UUID subjectId,
            @NotNull UUID sectionId,
            LocalDate effectiveFrom
    ) {}

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Page<FacultyAssignmentDto>>> listAssignments(
            @RequestParam(required = false) UUID teacherId,
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) UUID subjectId,
            @RequestParam(required = false) UUID sectionId,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        DepartmentCode deptVo = (departmentCode == null || departmentCode.isBlank())
                ? null
                : new DepartmentCode(departmentCode);
        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by("createdAt").descending()
        );

        Page<FacultyAssignmentDto> result = assignmentRepository
                .searchAssignments(teacherId, deptVo, subjectId, sectionId, activeOnly, pageable)
                .map(this::toDto);

        return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> createAssignment(
            @Valid @RequestBody CreateAssignmentRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        TeacherEntity teacher = teacherRepository.findById(req.teacherId()).orElse(null);
        SubjectEntity subject = subjectRepository.findById(req.subjectId()).orElse(null);
        SectionEntity section = sectionRepository.findById(req.sectionId()).orElse(null);

        if (teacher == null || subject == null || section == null) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_REFERENCE", "Teacher, subject, or section not found", List.of(), clock.instant()));
        }
        if (teacher.getTeacherStatus() != TeacherStatus.ACTIVE) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INELIGIBLE_TEACHER", "Only ACTIVE teachers can be assigned", List.of(), clock.instant()));
        }
        if (!subject.isActive() || !section.isActive()) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INACTIVE_ACADEMIC_ENTITY", "Subject and section must be active", List.of(), clock.instant()));
        }

        UUID yearId = section.getSemester().getAcademicYear().getId();
        if (assignmentRepository.existsByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId(
                teacher.getId(), subject.getId(), section.getId(), yearId)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_ASSIGNMENT", "Teacher is already assigned to this subject and section", List.of(), clock.instant()));
        }

        LocalDate fromDate = req.effectiveFrom() != null ? req.effectiveFrom() : LocalDate.now(clock);
        FacultyAssignmentEntity saved = assignmentRepository.save(new FacultyAssignmentEntity(
                UUID.randomUUID(),
                teacher,
                subject,
                section.getDepartment(),
                section,
                section.getSemester().getAcademicYear(),
                fromDate,
                null,
                true
        ));
        auditService.record(admin.getUsername(), saved.getId(), "FACULTY_ASSIGNMENT_CREATED", "SUCCESS",
                teacher.getFacultyId().value() + " -> " + subject.getCode().value());

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(toDto(saved), clock.instant()));
    }

    @PatchMapping("/{id}/deactivate")
    @Transactional
    public ResponseEntity<?> deactivateAssignment(
            @PathVariable UUID id,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        FacultyAssignmentEntity entity = assignmentRepository.findById(id).orElse(null);
        if (entity == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("NOT_FOUND", "Faculty assignment not found", List.of(), clock.instant()));
        }
        entity.deactivate(LocalDate.now(clock));
        assignmentRepository.save(entity);
        auditService.record(admin.getUsername(), id, "FACULTY_ASSIGNMENT_DEACTIVATED", "SUCCESS",
                entity.getTeacher().getFacultyId().value());
        return ResponseEntity.ok(ApiResponse.ok(toDto(entity), clock.instant()));
    }

    private FacultyAssignmentDto toDto(FacultyAssignmentEntity fa) {
        return new FacultyAssignmentDto(
                fa.getId(),
                fa.getTeacher().getId(),
                fa.getTeacher().getFacultyId().value(),
                fa.getTeacher().getFirstName() + " " + fa.getTeacher().getLastName(),
                fa.getSubject().getId(),
                fa.getSubject().getCode().value(),
                fa.getSubject().getName(),
                fa.getDepartment().getCode().value(),
                fa.getAcademicYear().getYearLabel(),
                fa.getSection().getSemester().getSemesterNumber(),
                fa.getSection().getId(),
                fa.getSection().getSectionName(),
                fa.getEffectiveFrom(),
                fa.getEffectiveTo(),
                fa.isActive()
        );
    }
}
