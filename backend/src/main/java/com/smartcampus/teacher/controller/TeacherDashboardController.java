package com.smartcampus.teacher.controller;

import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import java.time.Clock;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Teacher portal endpoints strictly scoped to the authenticated lecturer's
 * {@code teacherId} and active {@link FacultyAssignmentEntity} sections.
 */
@RestController
@RequestMapping("/api/v1/teacher")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherDashboardController {

    private final TeacherJpaRepository teacherRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final StudentJpaRepository studentRepository;
    private final Clock clock;

    public TeacherDashboardController(
            TeacherJpaRepository teacherRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            StudentJpaRepository studentRepository,
            Clock clock
    ) {
        this.teacherRepository = teacherRepository;
        this.assignmentRepository = assignmentRepository;
        this.studentRepository = studentRepository;
        this.clock = clock;
    }

    public record TeacherProfileView(
            UUID teacherId,
            String facultyId,
            String fullName,
            String email,
            String mobileNumber,
            String departmentCode,
            String departmentName,
            String designation,
            TeacherStatus status
    ) {}

    public record TeacherAssignmentView(
            UUID assignmentId,
            String subjectCode,
            String subjectName,
            int credits,
            String departmentCode,
            String academicYearLabel,
            int semesterNumber,
            UUID sectionId,
            String sectionName
    ) {}

    public record AssignedStudentView(
            UUID studentId,
            String usn,
            String fullName,
            String email
    ) {}

    public record TeacherDashboardDto(
            TeacherProfileView profile,
            int assignedSubjectsCount,
            int assignedSectionsCount,
            long distinctAssignedStudentsCount,
            List<TeacherAssignmentView> assignments
    ) {}

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getDashboard(@AuthenticationPrincipal SmartCampusUserDetails principal) {
        TeacherEntity teacher = loadTeacher(principal);
        if (teacher == null) {
            return notLinked();
        }
        List<FacultyAssignmentEntity> activeAssignments = assignmentRepository.findByTeacherIdAndActiveTrue(teacher.getId());
        List<TeacherAssignmentView> assignmentViews = activeAssignments.stream().map(this::toAssignmentView).toList();
        int distinctSubjects = (int) activeAssignments.stream().map(a -> a.getSubject().getId()).distinct().count();
        int distinctSections = (int) activeAssignments.stream().map(a -> a.getSection().getId()).distinct().count();
        long distinctStudents = studentRepository.countDistinctStudentsAssignedToTeacher(teacher.getId());

        return ResponseEntity.ok(ApiResponse.ok(new TeacherDashboardDto(
                toProfileView(teacher),
                distinctSubjects,
                distinctSections,
                distinctStudents,
                assignmentViews
        ), clock.instant()));
    }

    @GetMapping("/profile")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getProfile(@AuthenticationPrincipal SmartCampusUserDetails principal) {
        TeacherEntity teacher = loadTeacher(principal);
        if (teacher == null) {
            return notLinked();
        }
        return ResponseEntity.ok(ApiResponse.ok(toProfileView(teacher), clock.instant()));
    }

    @GetMapping("/assignments")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getAssignments(@AuthenticationPrincipal SmartCampusUserDetails principal) {
        TeacherEntity teacher = loadTeacher(principal);
        if (teacher == null) {
            return notLinked();
        }
        List<TeacherAssignmentView> list = assignmentRepository.findByTeacherIdAndActiveTrue(teacher.getId())
                .stream().map(this::toAssignmentView).toList();
        return ResponseEntity.ok(ApiResponse.ok(list, clock.instant()));
    }

    @GetMapping("/students")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getAssignedStudents(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        TeacherEntity teacher = loadTeacher(principal);
        if (teacher == null) {
            return notLinked();
        }
        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by("student.usn").ascending()
        );
        Page<AssignedStudentView> students = studentRepository
                .findStudentsAssignedToTeacher(teacher.getId(), search, pageable)
                .map(this::toStudentView);
        return ResponseEntity.ok(ApiResponse.ok(students, clock.instant()));
    }

    private TeacherEntity loadTeacher(SmartCampusUserDetails principal) {
        if (principal.getTeacherId() == null) return null;
        return teacherRepository.findById(principal.getTeacherId()).orElse(null);
    }

    private ResponseEntity<ApiError> notLinked() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("PROFILE_NOT_FOUND", "Teacher profile not linked", List.of(), clock.instant()));
    }

    private TeacherProfileView toProfileView(TeacherEntity t) {
        return new TeacherProfileView(
                t.getId(),
                t.getFacultyId().value(),
                t.getFirstName() + " " + t.getLastName(),
                t.getEmail().value(),
                t.getMobileNumber(),
                t.getDepartment().getCode().value(),
                t.getDepartment().getName(),
                t.getDesignation(),
                t.getTeacherStatus()
        );
    }

    private TeacherAssignmentView toAssignmentView(FacultyAssignmentEntity fa) {
        return new TeacherAssignmentView(
                fa.getId(),
                fa.getSubject().getCode().value(),
                fa.getSubject().getName(),
                fa.getSubject().getCredits(),
                fa.getDepartment().getCode().value(),
                fa.getAcademicYear().getYearLabel(),
                fa.getSection().getSemester().getSemesterNumber(),
                fa.getSection().getId(),
                fa.getSection().getSectionName()
        );
    }

    private AssignedStudentView toStudentView(StudentEntity s) {
        return new AssignedStudentView(
                s.getId(),
                s.getUsn().value(),
                s.getFirstName() + " " + s.getLastName(),
                s.getEmail().value()
        );
    }
}
