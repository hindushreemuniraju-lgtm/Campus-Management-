package com.smartcampus.admin.controller;

import com.smartcampus.audit.persistence.entity.AuthenticationAuditLogEntity;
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
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.security.TokenUtil;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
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
 * Administrator-only account management, minimal faculty provisioning, and audit log endpoints.
 */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAccountController {

    private final UserJpaRepository userRepository;
    private final RoleJpaRepository roleRepository;
    private final TeacherJpaRepository teacherRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final AuthAuditService auditService;
    private final Clock clock;

    public AdminAccountController(
            UserJpaRepository userRepository,
            RoleJpaRepository roleRepository,
            TeacherJpaRepository teacherRepository,
            DepartmentJpaRepository departmentRepository,
            PasswordEncoder passwordEncoder,
            AuthService authService,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.teacherRepository = teacherRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record AccountSummaryDto(
            UUID userId,
            String loginIdentifier,
            AccountStatus accountStatus,
            boolean mustChangePassword,
            Instant lastLoginAt,
            Instant createdAt
    ) {}

    public record RegisterTeacherRequest(
            @NotBlank String facultyId,
            @NotBlank String firstName,
            @NotBlank String lastName,
            @NotBlank String email,
            @NotBlank String mobileNumber,
            @NotBlank String departmentCode,
            @NotBlank String designation
    ) {}

    public record RegisterTeacherResponse(
            UUID teacherId,
            UUID userId,
            String facultyId,
            String devActivationToken
    ) {}

    public record UpdateAccountStatusRequest(@NotNull AccountStatus status) {}

    public record ActivationTokenResponse(UUID userId, String loginIdentifier, String devActivationToken) {}

    @GetMapping("/accounts/students")
    public ResponseEntity<ApiResponse<Page<AccountSummaryDto>>> listStudentAccounts(
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by("loginIdentifier").ascending()
        );
        Page<AccountSummaryDto> result = userRepository.searchStudentAccounts(status, search, pageable)
                .map(u -> new AccountSummaryDto(
                        u.getId(), u.getLoginIdentifier(), u.getAccountStatus(),
                        u.isMustChangePassword(), u.getLastLoginAt(), u.getCreatedAt()));
        return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
    }

    @GetMapping("/accounts/teachers")
    public ResponseEntity<ApiResponse<Page<AccountSummaryDto>>> listTeacherAccounts(
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by("loginIdentifier").ascending()
        );
        Page<AccountSummaryDto> result = userRepository.searchTeacherAccounts(status, search, pageable)
                .map(u -> new AccountSummaryDto(
                        u.getId(), u.getLoginIdentifier(), u.getAccountStatus(),
                        u.isMustChangePassword(), u.getLastLoginAt(), u.getCreatedAt()));
        return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
    }

    @PostMapping("/teachers")
    @Transactional
    public ResponseEntity<?> registerTeacher(
            @Valid @RequestBody RegisterTeacherRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        FacultyId facultyId = new FacultyId(req.facultyId());
        if (teacherRepository.existsByFacultyId(facultyId) || userRepository.existsByLoginIdentifier(facultyId.value())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_FACULTY_ID", "Faculty ID already exists", List.of(), clock.instant()));
        }

        DepartmentEntity dept = departmentRepository.findByCode(new DepartmentCode(req.departmentCode()))
                .orElse(null);
        if (dept == null) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_DEPARTMENT", "Department not found", List.of(), clock.instant()));
        }

        TeacherEntity teacher = teacherRepository.save(new TeacherEntity(
                UUID.randomUUID(),
                facultyId,
                req.firstName().trim(),
                req.lastName().trim(),
                new EmailAddress(req.email()),
                req.mobileNumber().trim(),
                dept,
                req.designation().trim(),
                TeacherStatus.ACTIVE
        ));

        RoleEntity teacherRole = roleRepository.findByName(UserRole.TEACHER)
                .orElseThrow(() -> new IllegalStateException("TEACHER role missing"));
        UserEntity user = userRepository.save(new UserEntity(
                UUID.randomUUID(),
                facultyId.value(),
                passwordEncoder.encode(TokenUtil.generateRawToken()),
                AccountStatus.PENDING_ACTIVATION,
                true,
                null,
                teacher.getId(),
                Set.of(teacherRole)
        ));

        String rawToken = authService.issueActivationToken(user, admin.getUsername());
        auditService.record(admin.getUsername(), user.getId(), "TEACHER_CREATED", "SUCCESS", "Faculty account created");

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                new RegisterTeacherResponse(teacher.getId(), user.getId(), facultyId.value(), rawToken),
                clock.instant()
        ));
    }

    @PatchMapping("/accounts/{userId}/status")
    @Transactional
    public ResponseEntity<?> updateAccountStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateAccountStatusRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        UserEntity user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("USER_NOT_FOUND", "User account not found", List.of(), clock.instant()));
        }
        user.setAccountStatus(req.status());
        userRepository.save(user);
        auditService.record(admin.getUsername(), userId, "ACCOUNT_STATUS_CHANGED", "SUCCESS", "Status -> " + req.status());

        return ResponseEntity.ok(ApiResponse.ok(
                new AccountSummaryDto(user.getId(), user.getLoginIdentifier(), user.getAccountStatus(),
                        user.isMustChangePassword(), user.getLastLoginAt(), user.getCreatedAt()),
                clock.instant()
        ));
    }

    @PostMapping("/accounts/{userId}/activation-token")
    @Transactional
    public ResponseEntity<?> issueActivationToken(
            @PathVariable UUID userId,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        UserEntity user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("USER_NOT_FOUND", "User account not found", List.of(), clock.instant()));
        }
        String rawToken = authService.issueActivationToken(user, admin.getUsername());
        return ResponseEntity.ok(ApiResponse.ok(
                new ActivationTokenResponse(user.getId(), user.getLoginIdentifier(), rawToken),
                clock.instant()
        ));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<ApiResponse<Page<AuthenticationAuditLogEntity>>> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(auditService.getRecentLogs(page, size), clock.instant()));
    }
}
