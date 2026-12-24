package com.smartcampus.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartcampus.common.domain.AcademicPeriod;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.common.exception.DuplicateUsnException;
import com.smartcampus.common.exception.InvalidAcademicEnrollmentException;
import com.smartcampus.common.persistence.entity.AcademicPeriodEmbeddable;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.student.domain.Student;
import com.smartcampus.student.persistence.entity.ParentEntity;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.entity.StudentParentEntity;
import com.smartcampus.student.persistence.repository.ParentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentParentJpaRepository;
import com.smartcampus.student.service.AcademicPersistenceService;
import com.smartcampus.student.validation.DefaultUsnValidationPolicy;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Full PostgreSQL integration test suite verifying Flyway V1-V5 migrations,
 * constraints, relationships, historical enrollments, transactions, pagination,
 * and optimistic locking against a real PostgreSQL 16 container.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class AcademicPersistenceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private DepartmentJpaRepository departmentRepo;
    @Autowired private AcademicYearJpaRepository yearRepo;
    @Autowired private SemesterJpaRepository semesterRepo;
    @Autowired private SectionJpaRepository sectionRepo;
    @Autowired private SubjectJpaRepository subjectRepo;
    @Autowired private StudentJpaRepository studentRepo;
    @Autowired private TeacherJpaRepository teacherRepo;
    @Autowired private ParentJpaRepository parentRepo;
    @Autowired private StudentParentJpaRepository studentParentRepo;
    @Autowired private StudentEnrollmentJpaRepository enrollmentRepo;
    @Autowired private FacultyAssignmentJpaRepository assignmentRepo;
    @Autowired private AcademicPersistenceService academicService;
    @Autowired private Clock clock;

    private final DefaultUsnValidationPolicy usnPolicy = new DefaultUsnValidationPolicy();

    @Test
    void persistsAcademicHierarchyEnforcesConstraintsAndSupportsPagination() {
        DepartmentEntity cse = departmentRepo.save(
                new DepartmentEntity(UUID.randomUUID(), new DepartmentCode("CSE"), "Computer Science", true));

        AcademicYearEntity year = yearRepo.save(new AcademicYearEntity(
                UUID.randomUUID(),
                "2026-27",
                new AcademicPeriodEmbeddable(new AcademicPeriod(
                        LocalDate.of(2026, 8, 1), LocalDate.of(2027, 5, 31))),
                true
        ));

        SemesterEntity sem3 = semesterRepo.save(new SemesterEntity(
                UUID.randomUUID(),
                year,
                (short) 3,
                new AcademicPeriodEmbeddable(new AcademicPeriod(
                        LocalDate.of(2026, 8, 1), LocalDate.of(2026, 12, 31))),
                true
        ));

        SemesterEntity sem4 = semesterRepo.save(new SemesterEntity(
                UUID.randomUUID(),
                year,
                (short) 4,
                new AcademicPeriodEmbeddable(new AcademicPeriod(
                        LocalDate.of(2027, 1, 1), LocalDate.of(2027, 5, 31))),
                true
        ));

        SectionEntity secA = sectionRepo.save(new SectionEntity(UUID.randomUUID(), cse, sem3, "A", true));
        SectionEntity secA4 = sectionRepo.save(new SectionEntity(UUID.randomUUID(), cse, sem4, "A", true));

        SubjectEntity javaSub = subjectRepo.save(new SubjectEntity(
                UUID.randomUUID(), new SubjectCode("CS301"), "Java Programming", (short) 4, SubjectType.THEORY, true));

        TeacherEntity prof = teacherRepo.save(new TeacherEntity(
                UUID.randomUUID(),
                new FacultyId("FAC104"),
                "Suresh",
                "Kumar",
                new EmailAddress("prof.kumar@example.edu"),
                "+919000000020",
                cse,
                "Associate Professor",
                TeacherStatus.ACTIVE
        ));

        assignmentRepo.save(new FacultyAssignmentEntity(
                UUID.randomUUID(), prof, javaSub, cse, secA, year, LocalDate.of(2026, 8, 1), null, true));

        // 1. Atomic student + initial enrollment persistence
        Student rahul = new Student(
                UUID.randomUUID(),
                new StudentUsn("1XX26CS001"),
                "Rahul",
                "Kumar",
                LocalDate.of(2007, 8, 15),
                new EmailAddress("rahul.kumar@example.edu"),
                "+919000000001",
                StudentStatus.ACTIVE,
                usnPolicy,
                clock
        );
        academicService.registerStudentWithEnrollment(
                rahul, cse.getId(), year.getId(), sem3.getId(), secA.getId(), LocalDate.of(2026, 8, 1));

        // 2. Parent & student-parent relationship
        ParentEntity parent = parentRepo.save(new ParentEntity(
                UUID.randomUUID(), "Suresh Kumar", "+919000000011", true, Instant.now(clock)));
        studentParentRepo.save(new StudentParentEntity(
                UUID.randomUUID(),
                studentRepo.findByUsn(new StudentUsn("1XX26CS001")).orElseThrow(),
                parent,
                "FATHER",
                true,
                Instant.now(clock)
        ));
        assertThat(studentParentRepo.findByStudentId(rahul.getId())).hasSize(1);

        // 3. Duplicate USN rejected
        assertThatThrownBy(() -> academicService.registerStudentWithEnrollment(
                rahul, cse.getId(), year.getId(), sem3.getId(), secA.getId(), LocalDate.of(2026, 8, 1)))
                .isInstanceOf(DuplicateUsnException.class);

        // 4. Transaction rollback on invalid enrollment leaves no orphan student
        Student invalidEnrollStudent = new Student(
                UUID.randomUUID(),
                new StudentUsn("1XX26CS099"),
                "Test",
                "Rollback",
                LocalDate.of(2007, 9, 10),
                new EmailAddress("rollback@example.edu"),
                "+919000000099",
                StudentStatus.ACTIVE,
                usnPolicy,
                clock
        );
        assertThatThrownBy(() -> academicService.registerStudentWithEnrollment(
                invalidEnrollStudent, cse.getId(), year.getId(), sem3.getId(), UUID.randomUUID(), LocalDate.of(2026, 8, 1)))
                .isInstanceOf(InvalidAcademicEnrollmentException.class);
        assertThat(studentRepo.existsByUsn(new StudentUsn("1XX26CS099"))).isFalse();

        // 5. Historical enrollment preservation on promotion
        academicService.promoteStudent(
                rahul.getId(), cse.getId(), year.getId(), sem4.getId(), secA4.getId(), LocalDate.of(2027, 1, 2));
        List<StudentEnrollmentEntity> history = enrollmentRepo.findByStudentIdOrderByEnrolledOnDesc(rahul.getId());
        assertThat(history).hasSize(2);
        assertThat(history.stream().filter(StudentEnrollmentEntity::isActive).count()).isEqualTo(1);

        // 6. Pagination & filtering
        Page<Student> page = academicService.findActiveByDepartment(new DepartmentCode("CSE"), 0, 10);
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().getFirst().getUsn().value()).isEqualTo("1XX26CS001");

        // 7. Optimistic locking (@Version)
        DepartmentEntity copy1 = departmentRepo.findById(cse.getId()).orElseThrow();
        DepartmentEntity copy2 = departmentRepo.findById(cse.getId()).orElseThrow();
        copy1.setName("Computer Science & Engineering");
        departmentRepo.saveAndFlush(copy1);

        copy2.setName("CSE Updated Stale");
        assertThatThrownBy(() -> departmentRepo.saveAndFlush(copy2))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        // 8. Database-level unique constraint check on faculty_id
        TeacherEntity dupFaculty = new TeacherEntity(
                UUID.randomUUID(),
                new FacultyId("FAC104"),
                "Dup",
                "Prof",
                new EmailAddress("dup.prof@example.edu"),
                "+919000000021",
                cse,
                "Lecturer",
                TeacherStatus.ACTIVE
        );
        assertThatThrownBy(() -> teacherRepo.saveAndFlush(dupFaculty))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
