package com.smartcampus.student.controller;

import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Student portal endpoints strictly scoped to the authenticated student's own
 * {@code studentId} from the security context.
 */
@RestController
@RequestMapping("/api/v1/student")
@PreAuthorize("hasRole('STUDENT')")
public class StudentDashboardController {

    private final StudentJpaRepository studentRepository;
    private final StudentEnrollmentJpaRepository enrollmentRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final Clock clock;

    public StudentDashboardController(
            StudentJpaRepository studentRepository,
            StudentEnrollmentJpaRepository enrollmentRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            Clock clock
    ) {
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.clock = clock;
    }

    public record ActiveEnrollmentView(
            String departmentCode,
            String departmentName,
            String academicYearLabel,
            int semesterNumber,
            String sectionName,
            LocalDate enrolledOn,
            boolean active
    ) {}

    public record StudentSubjectView(
            String subjectCode,
            String subjectName,
            int credits,
            SubjectType subjectType,
            String lecturerName,
            String facultyId
    ) {}

    public record StudentProfileView(
            UUID studentId,
            String usn,
            String fullName,
            String email,
            String mobileNumber,
            StudentStatus status,
            ActiveEnrollmentView activeEnrollment,
            List<ActiveEnrollmentView> enrollmentHistory
    ) {}

    public record StudentDashboardDto(
            StudentProfileView profile,
            int registeredSubjectsCount,
            List<StudentSubjectView> subjects
    ) {}

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getDashboard(@AuthenticationPrincipal SmartCampusUserDetails principal) {
        StudentEntity student = loadStudent(principal);
        if (student == null) return notLinked();

        StudentProfileView profile = buildProfile(student);
        List<StudentSubjectView> subjects = loadSubjectsForActiveEnrollment(student.getId());

        return ResponseEntity.ok(ApiResponse.ok(
                new StudentDashboardDto(profile, subjects.size(), subjects),
                clock.instant()
        ));
    }

    @GetMapping("/profile")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getProfile(@AuthenticationPrincipal SmartCampusUserDetails principal) {
        StudentEntity student = loadStudent(principal);
        if (student == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(buildProfile(student), clock.instant()));
    }

    @GetMapping("/subjects")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getSubjects(@AuthenticationPrincipal SmartCampusUserDetails principal) {
        StudentEntity student = loadStudent(principal);
        if (student == null) return notLinked();
        return ResponseEntity.ok(ApiResponse.ok(loadSubjectsForActiveEnrollment(student.getId()), clock.instant()));
    }

    private StudentEntity loadStudent(SmartCampusUserDetails principal) {
        if (principal.getStudentId() == null) return null;
        return studentRepository.findById(principal.getStudentId()).orElse(null);
    }

    private ResponseEntity<ApiError> notLinked() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiError.of("PROFILE_NOT_FOUND", "Student profile not linked", List.of(), clock.instant()));
    }

    private StudentProfileView buildProfile(StudentEntity s) {
        List<StudentEnrollmentEntity> all = enrollmentRepository.findByStudentIdOrderByEnrolledOnDesc(s.getId());
        List<ActiveEnrollmentView> history = all.stream().map(this::toEnrollmentView).toList();
        ActiveEnrollmentView active = all.stream()
                .filter(StudentEnrollmentEntity::isActive)
                .findFirst()
                .map(this::toEnrollmentView)
                .orElse(null);

        return new StudentProfileView(
                s.getId(),
                s.getUsn().value(),
                s.getFirstName() + " " + s.getLastName(),
                s.getEmail().value(),
                s.getMobileNumber(),
                s.getStudentStatus(),
                active,
                history
        );
    }

    private List<StudentSubjectView> loadSubjectsForActiveEnrollment(UUID studentId) {
        return enrollmentRepository.findByStudentIdAndActiveTrue(studentId)
                .map(en -> assignmentRepository.findBySectionIdAndActiveTrue(en.getSection().getId())
                        .stream()
                        .map(this::toSubjectView)
                        .toList())
                .orElse(List.of());
    }

    private ActiveEnrollmentView toEnrollmentView(StudentEnrollmentEntity e) {
        return new ActiveEnrollmentView(
                e.getDepartment().getCode().value(),
                e.getDepartment().getName(),
                e.getAcademicYear().getYearLabel(),
                e.getSemester().getSemesterNumber(),
                e.getSection().getSectionName(),
                e.getEnrolledOn(),
                e.isActive()
        );
    }

    private StudentSubjectView toSubjectView(FacultyAssignmentEntity fa) {
        return new StudentSubjectView(
                fa.getSubject().getCode().value(),
                fa.getSubject().getName(),
                fa.getSubject().getCredits(),
                fa.getSubject().getSubjectType(),
                fa.getTeacher().getFirstName() + " " + fa.getTeacher().getLastName(),
                fa.getTeacher().getFacultyId().value()
        );
    }
}
