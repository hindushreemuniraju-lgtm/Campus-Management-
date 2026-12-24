package com.smartcampus.teacher.controller;

import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teachers")
public class TeacherProfileController {

    private final TeacherJpaRepository teacherRepository;
    private final Clock clock;

    public TeacherProfileController(TeacherJpaRepository teacherRepository, Clock clock) {
        this.teacherRepository = teacherRepository;
        this.clock = clock;
    }

    public record TeacherProfileDto(
            UUID teacherId,
            String facultyId,
            String firstName,
            String lastName,
            String email,
            String designation,
            TeacherStatus status
    ) {}

    @GetMapping("/me")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> getMyProfile(@AuthenticationPrincipal SmartCampusUserDetails principal) {
        if (principal.getTeacherId() == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("PROFILE_NOT_FOUND", "Teacher profile not linked", List.of(), clock.instant()));
        }
        TeacherEntity entity = teacherRepository.findById(principal.getTeacherId()).orElse(null);
        if (entity == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("PROFILE_NOT_FOUND", "Teacher profile not found", List.of(), clock.instant()));
        }
        return ResponseEntity.ok(ApiResponse.ok(
                new TeacherProfileDto(
                        entity.getId(),
                        entity.getFacultyId().value(),
                        entity.getFirstName(),
                        entity.getLastName(),
                        entity.getEmail().value(),
                        entity.getDesignation(),
                        entity.getTeacherStatus()
                ),
                clock.instant()
        ));
    }
}
