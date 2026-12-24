package com.smartcampus.admin.controller;

import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Provides SQL-aggregated institutional overview metrics for the Administrator Dashboard.
 */
@RestController
@RequestMapping("/api/v1/admin/dashboard")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardController {

    private final StudentJpaRepository studentRepository;
    private final TeacherJpaRepository teacherRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final SubjectJpaRepository subjectRepository;
    private final UserJpaRepository userRepository;
    private final Clock clock;

    public AdminDashboardController(
            StudentJpaRepository studentRepository,
            TeacherJpaRepository teacherRepository,
            DepartmentJpaRepository departmentRepository,
            SubjectJpaRepository subjectRepository,
            UserJpaRepository userRepository,
            Clock clock
    ) {
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.departmentRepository = departmentRepository;
        this.subjectRepository = subjectRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    public record DistributionItem(String label, long count) {}

    public record AdminDashboardDto(
            long totalStudents,
            long activeStudents,
            long totalTeachers,
            long activeDepartments,
            long totalSubjects,
            long pendingActivations,
            long activeUserAccounts,
            long disabledUserAccounts,
            long recentRegistrations7Days,
            List<DistributionItem> studentsByDepartment,
            List<DistributionItem> studentsBySemester,
            List<DistributionItem> accountsByStatus
    ) {}

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<AdminDashboardDto>> getDashboard() {
        Instant now = clock.instant();
        Instant sevenDaysAgo = now.minus(Duration.ofDays(7));

        long totalStudents = studentRepository.count();
        long activeStudents = studentRepository.countByStudentStatus(StudentStatus.ACTIVE);
        long totalTeachers = teacherRepository.count();
        long activeDepartments = departmentRepository.countByActiveTrue();
        long totalSubjects = subjectRepository.count();
        long pendingActivations = userRepository.countByAccountStatus(AccountStatus.PENDING_ACTIVATION);
        long activeUsers = userRepository.countByAccountStatus(AccountStatus.ACTIVE);
        long disabledUsers = userRepository.countByAccountStatus(AccountStatus.DISABLED);
        long recentRegs = studentRepository.countCreatedSince(sevenDaysAgo);

        List<DistributionItem> byDept = studentRepository.countActiveStudentsByDepartment().stream()
                .map(row -> new DistributionItem(((DepartmentCode) row[0]).value(), (Long) row[2]))
                .toList();

        List<DistributionItem> bySem = studentRepository.countActiveStudentsBySemester().stream()
                .map(row -> new DistributionItem("Sem " + row[0], (Long) row[1]))
                .toList();

        List<DistributionItem> byAccount = List.of(
                new DistributionItem("Active", activeUsers),
                new DistributionItem("Pending", pendingActivations),
                new DistributionItem("Disabled", disabledUsers)
        );

        AdminDashboardDto dto = new AdminDashboardDto(
                totalStudents,
                activeStudents,
                totalTeachers,
                activeDepartments,
                totalSubjects,
                pendingActivations,
                activeUsers,
                disabledUsers,
                recentRegs,
                byDept,
                bySem,
                byAccount
        );
        return ResponseEntity.ok(ApiResponse.ok(dto, now));
    }
}
