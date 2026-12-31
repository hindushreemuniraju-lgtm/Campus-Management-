package com.smartcampus.admin.controller;

import com.smartcampus.admin.persistence.entity.InstitutionProfileEntity;
import com.smartcampus.admin.persistence.repository.InstitutionProfileJpaRepository;
import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.domain.TimetableStatus;
import com.smartcampus.timetable.persistence.repository.TimetableVersionJpaRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * First-time college setup checklist & institution profile endpoint.
 * Reuses existing academic, import, and timetable modules rather than duplicating workflows.
 */
@RestController
@RequestMapping("/api/v1/admin/setup")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSetupController {

    private final InstitutionProfileJpaRepository institutionProfileRepository;
    private final AcademicYearJpaRepository academicYearRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final SemesterJpaRepository semesterRepository;
    private final SectionJpaRepository sectionRepository;
    private final SubjectJpaRepository subjectRepository;
    private final TeacherJpaRepository teacherRepository;
    private final StudentJpaRepository studentRepository;
    private final TimetableVersionJpaRepository timetableVersionRepository;
    private final UserJpaRepository userRepository;
    private final AuthAuditService auditService;
    private final Clock clock;

    public AdminSetupController(
            InstitutionProfileJpaRepository institutionProfileRepository,
            AcademicYearJpaRepository academicYearRepository,
            DepartmentJpaRepository departmentRepository,
            SemesterJpaRepository semesterRepository,
            SectionJpaRepository sectionRepository,
            SubjectJpaRepository subjectRepository,
            TeacherJpaRepository teacherRepository,
            StudentJpaRepository studentRepository,
            TimetableVersionJpaRepository timetableVersionRepository,
            UserJpaRepository userRepository,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.institutionProfileRepository = institutionProfileRepository;
        this.academicYearRepository = academicYearRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.timetableVersionRepository = timetableVersionRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record InstitutionProfileDto(
            String institutionName,
            String institutionCode,
            String address,
            String contactEmail,
            String contactPhone,
            String campusTimezone,
            String updatedBy,
            Instant updatedAt
    ) {}

    public record UpdateInstitutionProfileRequest(
            @NotBlank @Size(max = 200) String institutionName,
            @Size(max = 40) String institutionCode,
            @Size(max = 400) String address,
            @Size(max = 160) String contactEmail,
            @Size(max = 40) String contactPhone,
            @Size(max = 64) String campusTimezone
    ) {}

    public record SetupStatusDto(
            InstitutionProfileDto institutionProfile,
            long academicYearCount,
            long departmentCount,
            long semesterCount,
            long sectionCount,
            long subjectCount,
            long teacherCount,
            long studentCount,
            long publishedTimetableCount,
            long adminCount,
            boolean primaryAdminConfigured,
            boolean institutionConfigured,
            boolean academicsConfigured,
            boolean facultyConfigured,
            boolean studentsConfigured,
            boolean timetablePublished
    ) {}

    @GetMapping("/status")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<SetupStatusDto>> getStatus() {
        InstitutionProfileDto profileDto = institutionProfileRepository
                .findById(InstitutionProfileEntity.SINGLETON_ID)
                .map(p -> new InstitutionProfileDto(
                        p.getInstitutionName(),
                        p.getInstitutionCode(),
                        p.getAddress(),
                        p.getContactEmail(),
                        p.getContactPhone(),
                        p.getCampusTimezone(),
                        p.getUpdatedBy(),
                        p.getUpdatedAt()
                ))
                .orElse(null);

        long academicYearCount = academicYearRepository.count();
        long departmentCount = departmentRepository.count();
        long semesterCount = semesterRepository.count();
        long sectionCount = sectionRepository.count();
        long subjectCount = subjectRepository.count();
        long teacherCount = teacherRepository.count();
        long studentCount = studentRepository.count();
        long publishedTimetableCount = timetableVersionRepository.countByStatus(TimetableStatus.PUBLISHED);
        long adminCount = userRepository.countDistinctAdminAccounts();
        boolean primaryAdminConfigured = userRepository.countActivePrimaryAdmins() > 0;

        SetupStatusDto dto = new SetupStatusDto(
                profileDto,
                academicYearCount,
                departmentCount,
                semesterCount,
                sectionCount,
                subjectCount,
                teacherCount,
                studentCount,
                publishedTimetableCount,
                adminCount,
                primaryAdminConfigured,
                profileDto != null,
                academicYearCount > 0 && departmentCount > 0 && semesterCount > 0 && sectionCount > 0,
                teacherCount > 0,
                studentCount > 0,
                publishedTimetableCount > 0
        );
        return ResponseEntity.ok(ApiResponse.ok(dto, clock.instant()));
    }

    @PutMapping("/institution-profile")
    @Transactional
    public ResponseEntity<?> updateInstitutionProfile(
            @Valid @RequestBody UpdateInstitutionProfileRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        String contactEmail = null;
        if (req.contactEmail() != null && !req.contactEmail().isBlank()) {
            try {
                contactEmail = new EmailAddress(req.contactEmail().trim()).value();
            } catch (IllegalArgumentException ex) {
                return ResponseEntity.badRequest()
                        .body(ApiError.of("INVALID_EMAIL", ex.getMessage(), List.of(), clock.instant()));
            }
        }

        String timezone = (req.campusTimezone() == null || req.campusTimezone().isBlank())
                ? "Asia/Kolkata"
                : req.campusTimezone().trim();
        try {
            ZoneId.of(timezone);
        } catch (Exception ex) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_TIMEZONE", "Unknown IANA timezone: " + timezone, List.of(), clock.instant()));
        }

        Instant now = clock.instant();
        String code = normalizeOptional(req.institutionCode());
        String address = normalizeOptional(req.address());
        String phone = normalizeOptional(req.contactPhone());

        InstitutionProfileEntity entity = institutionProfileRepository
                .findById(InstitutionProfileEntity.SINGLETON_ID)
                .orElse(null);

        if (entity == null) {
            entity = new InstitutionProfileEntity(
                    InstitutionProfileEntity.SINGLETON_ID,
                    req.institutionName().trim(),
                    code,
                    address,
                    contactEmail,
                    phone,
                    timezone,
                    admin.getUsername(),
                    now
            );
        } else {
            entity.update(
                    req.institutionName().trim(),
                    code,
                    address,
                    contactEmail,
                    phone,
                    timezone,
                    admin.getUsername(),
                    now
            );
        }
        institutionProfileRepository.save(entity);
        auditService.record(admin.getUsername(), entity.getId(), "INSTITUTION_PROFILE_UPDATED", "SUCCESS",
                "Institution profile saved");

        return ResponseEntity.ok(ApiResponse.ok(
                new InstitutionProfileDto(
                        entity.getInstitutionName(),
                        entity.getInstitutionCode(),
                        entity.getAddress(),
                        entity.getContactEmail(),
                        entity.getContactPhone(),
                        entity.getCampusTimezone(),
                        entity.getUpdatedBy(),
                        entity.getUpdatedAt()
                ),
                now
        ));
    }

    private String normalizeOptional(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
