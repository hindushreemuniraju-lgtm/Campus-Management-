package com.smartcampus.admin.controller;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.auth.service.AuthService;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.common.exception.InvalidAcademicEnrollmentException;
import com.smartcampus.common.exception.InvalidStudentDataException;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.security.TokenUtil;
import com.smartcampus.student.domain.Student;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.student.service.AcademicPersistenceService;
import com.smartcampus.student.validation.DefaultUsnValidationPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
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
 * Administrator student directory, individual registration, and profile management.
 */
@RestController
@RequestMapping("/api/v1/admin/students")
@PreAuthorize("hasRole('ADMIN')")
public class AdminStudentController {

    private final StudentJpaRepository studentRepository;
    private final StudentEnrollmentJpaRepository enrollmentRepository;
    private final UserJpaRepository userRepository;
    private final RoleJpaRepository roleRepository;
    private final SectionJpaRepository sectionRepository;
    private final AcademicPersistenceService academicPersistenceService;
    private final AuthService authService;
    private final AuthAuditService auditService;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Value("${smartcampus.security.expose-dev-tokens:true}")
    private boolean exposeDevTokens = true;

    public AdminStudentController(
            StudentJpaRepository studentRepository,
            StudentEnrollmentJpaRepository enrollmentRepository,
            UserJpaRepository userRepository,
            RoleJpaRepository roleRepository,
            SectionJpaRepository sectionRepository,
            AcademicPersistenceService academicPersistenceService,
            AuthService authService,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.sectionRepository = sectionRepository;
        this.academicPersistenceService = academicPersistenceService;
        this.authService = authService;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record StudentDirectoryItemDto(
            UUID id,
            String usn,
            String firstName,
            String lastName,
            String email,
            String departmentCode,
            Integer semesterNumber,
            String sectionName,
            String academicYearLabel,
            StudentStatus academicStatus,
            AccountStatus accountStatus
    ) {}

    public record EnrollmentHistoryDto(
            UUID id,
            String departmentCode,
            String academicYearLabel,
            int semesterNumber,
            String sectionName,
            LocalDate enrolledOn,
            LocalDate endedOn,
            boolean active
    ) {}

    public record StudentDetailDto(
            UUID id,
            String usn,
            String firstName,
            String lastName,
            LocalDate dateOfBirth,
            String email,
            String mobileNumber,
            StudentStatus academicStatus,
            UUID userId,
            AccountStatus accountStatus,
            List<EnrollmentHistoryDto> enrollments
    ) {}

    public record RegisterStudentRequest(
            @NotBlank String usn,
            @NotBlank String firstName,
            @NotBlank String lastName,
            @NotNull LocalDate dateOfBirth,
            @NotBlank String email,
            @NotBlank String mobileNumber,
            @NotNull UUID sectionId
    ) {}

    public record RegisterStudentResponse(
            UUID studentId,
            UUID userId,
            String usn,
            String devActivationToken
    ) {}

    public record UpdateStudentRequest(
            String firstName,
            String lastName,
            String email,
            String mobileNumber,
            StudentStatus academicStatus
    ) {}

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Page<StudentDirectoryItemDto>>> listStudents(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) Short semester,
            @RequestParam(required = false) String section,
            @RequestParam(required = false) StudentStatus academicStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        DepartmentCode deptVo = (departmentCode == null || departmentCode.isBlank())
                ? null
                : new DepartmentCode(departmentCode);

        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by("usn").ascending()
        );

        Page<StudentEntity> pageResult = studentRepository.searchDirectory(
                search, deptVo, semester, section, academicStatus, pageable);

        List<UUID> studentIds = pageResult.getContent().stream().map(StudentEntity::getId).toList();
        Map<UUID, StudentEnrollmentEntity> activeEnrollments = studentIds.isEmpty()
                ? Map.of()
                : enrollmentRepository.findByStudentIdInAndActiveTrue(studentIds).stream()
                        .collect(Collectors.toMap(e -> e.getStudent().getId(), e -> e, (a, b) -> a));

        Map<UUID, AccountStatus> accountStatuses = studentIds.isEmpty()
                ? Map.of()
                : userRepository.findByStudentIdIn(studentIds).stream()
                        .collect(Collectors.toMap(UserEntity::getStudentId, UserEntity::getAccountStatus, (a, b) -> a));

        Page<StudentDirectoryItemDto> dtoPage = pageResult.map(s -> {
            StudentEnrollmentEntity en = activeEnrollments.get(s.getId());
            return new StudentDirectoryItemDto(
                    s.getId(),
                    s.getUsn().value(),
                    s.getFirstName(),
                    s.getLastName(),
                    s.getEmail().value(),
                    en != null ? en.getDepartment().getCode().value() : null,
                    en != null ? (int) en.getSemester().getSemesterNumber() : null,
                    en != null ? en.getSection().getSectionName() : null,
                    en != null ? en.getAcademicYear().getYearLabel() : null,
                    s.getStudentStatus(),
                    accountStatuses.getOrDefault(s.getId(), AccountStatus.PENDING_ACTIVATION)
            );
        });

        return ResponseEntity.ok(ApiResponse.ok(dtoPage, clock.instant()));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getStudentDetail(@PathVariable UUID id) {
        StudentEntity student = studentRepository.findById(id).orElse(null);
        if (student == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("NOT_FOUND", "Student not found", List.of(), clock.instant()));
        }

        List<EnrollmentHistoryDto> history = enrollmentRepository.findByStudentIdOrderByEnrolledOnDesc(id).stream()
                .map(e -> new EnrollmentHistoryDto(
                        e.getId(),
                        e.getDepartment().getCode().value(),
                        e.getAcademicYear().getYearLabel(),
                        e.getSemester().getSemesterNumber(),
                        e.getSection().getSectionName(),
                        e.getEnrolledOn(),
                        e.getEndedOn(),
                        e.isActive()
                ))
                .toList();

        UserEntity user = userRepository.findByStudentIdIn(List.of(id)).stream().findFirst().orElse(null);

        return ResponseEntity.ok(ApiResponse.ok(new StudentDetailDto(
                student.getId(),
                student.getUsn().value(),
                student.getFirstName(),
                student.getLastName(),
                student.getDateOfBirth(),
                student.getEmail().value(),
                student.getMobileNumber(),
                student.getStudentStatus(),
                user != null ? user.getId() : null,
                user != null ? user.getAccountStatus() : AccountStatus.PENDING_ACTIVATION,
                history
        ), clock.instant()));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> registerStudent(
            @Valid @RequestBody RegisterStudentRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        SectionEntity section = sectionRepository.findById(req.sectionId()).orElse(null);
        if (section == null) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_SECTION", "Section not found", List.of(), clock.instant()));
        }

        try {
            StudentUsn usn = new StudentUsn(req.usn());
            if (studentRepository.existsByUsn(usn) || userRepository.existsByLoginIdentifier(usn.value())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(ApiError.of("DUPLICATE_USN", "USN already exists", List.of(), clock.instant()));
            }

            Student domain = new Student(
                    UUID.randomUUID(),
                    usn,
                    req.firstName(),
                    req.lastName(),
                    req.dateOfBirth(),
                    new EmailAddress(req.email()),
                    req.mobileNumber(),
                    StudentStatus.ACTIVE,
                    new DefaultUsnValidationPolicy(),
                    clock
            );

            Student saved = academicPersistenceService.registerStudentWithEnrollment(
                    domain,
                    section.getDepartment().getId(),
                    section.getSemester().getAcademicYear().getId(),
                    section.getSemester().getId(),
                    section.getId(),
                    LocalDate.now(clock)
            );

            RoleEntity studentRole = roleRepository.findByName(UserRole.STUDENT)
                    .orElseThrow(() -> new IllegalStateException("STUDENT role missing"));
            UserEntity user = userRepository.save(new UserEntity(
                    UUID.randomUUID(),
                    usn.value(),
                    "!PENDING!" + TokenUtil.sha256Hex(TokenUtil.generateRawToken()),
                    AccountStatus.PENDING_ACTIVATION,
                    true,
                    saved.getId(),
                    null,
                    Set.of(studentRole)
            ));

            String token = authService.issueActivationToken(user, admin.getUsername());
            auditService.record(admin.getUsername(), user.getId(), "STUDENT_REGISTERED", "SUCCESS", usn.value());

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.ok(new RegisterStudentResponse(saved.getId(), user.getId(), usn.value(), exposeDevTokens ? token : null), clock.instant()));
        } catch (InvalidStudentDataException | InvalidAcademicEnrollmentException | IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("VALIDATION_ERROR", ex.getMessage(), List.of(), clock.instant()));
        }
    }

    @PatchMapping("/{id}")
    @Transactional
    public ResponseEntity<?> updateStudent(
            @PathVariable UUID id,
            @RequestBody UpdateStudentRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        StudentEntity entity = studentRepository.findById(id).orElse(null);
        if (entity == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("NOT_FOUND", "Student not found", List.of(), clock.instant()));
        }

        String fn = (req.firstName() != null && !req.firstName().isBlank()) ? req.firstName().trim() : entity.getFirstName();
        String ln = (req.lastName() != null && !req.lastName().isBlank()) ? req.lastName().trim() : entity.getLastName();
        EmailAddress email = (req.email() != null && !req.email().isBlank()) ? new EmailAddress(req.email()) : entity.getEmail();
        String mobile = (req.mobileNumber() != null && !req.mobileNumber().isBlank()) ? req.mobileNumber().trim() : entity.getMobileNumber();

        entity.updateProfile(fn, ln, email, mobile);
        if (req.academicStatus() != null) {
            entity.setStudentStatus(req.academicStatus());
        }
        studentRepository.save(entity);
        auditService.record(admin.getUsername(), id, "STUDENT_UPDATED", "SUCCESS", entity.getUsn().value());

        return ResponseEntity.ok(ApiResponse.ok(
                new StudentDirectoryItemDto(entity.getId(), entity.getUsn().value(), entity.getFirstName(),
                        entity.getLastName(), entity.getEmail().value(), null, null, null, null,
                        entity.getStudentStatus(), null),
                clock.instant()
        ));
    }
}
