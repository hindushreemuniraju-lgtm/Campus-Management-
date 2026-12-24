package com.smartcampus.admin.controller;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrator teacher directory and profile management.
 * Teacher creation reuses {@code POST /api/v1/admin/teachers} in {@link AdminAccountController}.
 */
@RestController
@RequestMapping("/api/v1/admin/teachers")
@PreAuthorize("hasRole('ADMIN')")
public class AdminTeacherController {

    private final TeacherJpaRepository teacherRepository;
    private final UserJpaRepository userRepository;
    private final AuthAuditService auditService;
    private final Clock clock;

    public AdminTeacherController(
            TeacherJpaRepository teacherRepository,
            UserJpaRepository userRepository,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.teacherRepository = teacherRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record TeacherDirectoryItemDto(
            UUID id,
            String facultyId,
            String firstName,
            String lastName,
            String email,
            String mobileNumber,
            String departmentCode,
            String designation,
            TeacherStatus teacherStatus,
            UUID userId,
            AccountStatus accountStatus
    ) {}

    public record UpdateTeacherRequest(
            String firstName,
            String lastName,
            String email,
            String mobileNumber,
            String designation,
            TeacherStatus teacherStatus
    ) {}

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Page<TeacherDirectoryItemDto>>> listTeachers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String departmentCode,
            @RequestParam(required = false) TeacherStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        DepartmentCode deptVo = (departmentCode == null || departmentCode.isBlank())
                ? null
                : new DepartmentCode(departmentCode);

        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by("facultyId").ascending()
        );

        Page<TeacherEntity> pageResult = teacherRepository.searchDirectory(search, deptVo, status, pageable);
        List<UUID> teacherIds = pageResult.getContent().stream().map(TeacherEntity::getId).toList();
        Map<UUID, UserEntity> usersByTeacher = teacherIds.isEmpty()
                ? Map.of()
                : userRepository.findByTeacherIdIn(teacherIds).stream()
                        .collect(Collectors.toMap(UserEntity::getTeacherId, u -> u, (a, b) -> a));

        Page<TeacherDirectoryItemDto> dtoPage = pageResult.map(t -> {
            UserEntity u = usersByTeacher.get(t.getId());
            return new TeacherDirectoryItemDto(
                    t.getId(),
                    t.getFacultyId().value(),
                    t.getFirstName(),
                    t.getLastName(),
                    t.getEmail().value(),
                    t.getMobileNumber(),
                    t.getDepartment().getCode().value(),
                    t.getDesignation(),
                    t.getTeacherStatus(),
                    u != null ? u.getId() : null,
                    u != null ? u.getAccountStatus() : AccountStatus.PENDING_ACTIVATION
            );
        });

        return ResponseEntity.ok(ApiResponse.ok(dtoPage, clock.instant()));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getTeacher(@PathVariable UUID id) {
        TeacherEntity t = teacherRepository.findById(id).orElse(null);
        if (t == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("NOT_FOUND", "Teacher not found", List.of(), clock.instant()));
        }
        UserEntity u = userRepository.findByTeacherIdIn(List.of(id)).stream().findFirst().orElse(null);
        return ResponseEntity.ok(ApiResponse.ok(new TeacherDirectoryItemDto(
                t.getId(), t.getFacultyId().value(), t.getFirstName(), t.getLastName(),
                t.getEmail().value(), t.getMobileNumber(), t.getDepartment().getCode().value(),
                t.getDesignation(), t.getTeacherStatus(),
                u != null ? u.getId() : null,
                u != null ? u.getAccountStatus() : AccountStatus.PENDING_ACTIVATION
        ), clock.instant()));
    }

    @PatchMapping("/{id}")
    @Transactional
    public ResponseEntity<?> updateTeacher(
            @PathVariable UUID id,
            @RequestBody UpdateTeacherRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        TeacherEntity t = teacherRepository.findById(id).orElse(null);
        if (t == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("NOT_FOUND", "Teacher not found", List.of(), clock.instant()));
        }

        String fn = (req.firstName() != null && !req.firstName().isBlank()) ? req.firstName().trim() : t.getFirstName();
        String ln = (req.lastName() != null && !req.lastName().isBlank()) ? req.lastName().trim() : t.getLastName();
        EmailAddress email = (req.email() != null && !req.email().isBlank()) ? new EmailAddress(req.email()) : t.getEmail();
        String mobile = (req.mobileNumber() != null && !req.mobileNumber().isBlank()) ? req.mobileNumber().trim() : t.getMobileNumber();
        String desig = (req.designation() != null && !req.designation().isBlank()) ? req.designation().trim() : t.getDesignation();

        t.updateProfile(fn, ln, email, mobile, desig);
        if (req.teacherStatus() != null) {
            t.setTeacherStatus(req.teacherStatus());
        }
        teacherRepository.save(t);
        auditService.record(admin.getUsername(), id, "TEACHER_UPDATED", "SUCCESS", t.getFacultyId().value());

        return ResponseEntity.ok(ApiResponse.ok(new TeacherDirectoryItemDto(
                t.getId(), t.getFacultyId().value(), t.getFirstName(), t.getLastName(),
                t.getEmail().value(), t.getMobileNumber(), t.getDepartment().getCode().value(),
                t.getDesignation(), t.getTeacherStatus(), null, null
        ), clock.instant()));
    }
}
