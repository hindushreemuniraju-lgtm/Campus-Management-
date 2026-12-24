package com.smartcampus.student.controller;

import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Student profile endpoints enforcing role and object-level authorization.
 */
@RestController
@RequestMapping("/api/v1/students")
public class StudentProfileController {

    private final StudentJpaRepository studentRepository;
    private final Clock clock;

    public StudentProfileController(StudentJpaRepository studentRepository, Clock clock) {
        this.studentRepository = studentRepository;
        this.clock = clock;
    }

    public record StudentProfileDto(
            UUID studentId,
            String usn,
            String firstName,
            String lastName,
            String email,
            StudentStatus status
    ) {}

    @GetMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<?> getMyProfile(@AuthenticationPrincipal SmartCampusUserDetails principal) {
        if (principal.getStudentId() == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("PROFILE_NOT_FOUND", "Student profile not linked", List.of(), clock.instant()));
        }
        return loadProfile(principal.getStudentId());
    }

    @GetMapping("/{studentId}")
    @PreAuthorize("hasRole('STUDENT') or hasRole('ADMIN')")
    public ResponseEntity<?> getStudentProfileById(
            @PathVariable UUID studentId,
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (!isAdmin && !studentId.equals(principal.getStudentId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiError.of("FORBIDDEN", "Cannot access another student's profile", List.of(), clock.instant()));
        }
        return loadProfile(studentId);
    }

    private ResponseEntity<?> loadProfile(UUID studentId) {
        StudentEntity entity = studentRepository.findById(studentId).orElse(null);
        if (entity == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("PROFILE_NOT_FOUND", "Student profile not found", List.of(), clock.instant()));
        }
        return ResponseEntity.ok(ApiResponse.ok(
                new StudentProfileDto(
                        entity.getId(),
                        entity.getUsn().value(),
                        entity.getFirstName(),
                        entity.getLastName(),
                        entity.getEmail().value(),
                        entity.getStudentStatus()
                ),
                clock.instant()
        ));
    }
}
