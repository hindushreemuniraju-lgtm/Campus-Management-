package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartcampus.attendance.dto.AttendanceDtos.CreateSessionRequest;
import com.smartcampus.attendance.service.AttendanceSessionService;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.AcademicPeriod;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.common.persistence.entity.AcademicPeriodEmbeddable;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.notification.persistence.repository.NotificationOutboxJpaRepository;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.domain.AdjustmentApprovalMode;
import com.smartcampus.timetable.domain.AdjustmentStatus;
import com.smartcampus.timetable.domain.AdjustmentType;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.RoomType;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.ClassAdjustmentDto;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.CreateAdjustmentRequest;
import com.smartcampus.timetable.dto.ClassAdjustmentDtos.UpdateAdjustmentPolicyRequest;
import com.smartcampus.timetable.dto.TimetableDtos.CreateTimetableRequest;
import com.smartcampus.timetable.dto.TimetableDtos.UpsertEntryRequest;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import com.smartcampus.timetable.service.ClassAdjustmentService;
import com.smartcampus.timetable.service.PortalTimetableService;
import com.smartcampus.timetable.service.TimetableManagementService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class Phase6_5ClassAdjustmentIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private ClassAdjustmentService adjustmentService;
    @Autowired private TimetableManagementService timetableService;
    @Autowired private PortalTimetableService portalTimetableService;
    @Autowired private AttendanceSessionService attendanceService;
    @Autowired private NotificationOutboxJpaRepository outboxRepo;
    @Autowired private TimetableEntryJpaRepository entryRepo;
    @Autowired private DepartmentJpaRepository deptRepo;
    @Autowired private AcademicYearJpaRepository yearRepo;
    @Autowired private SemesterJpaRepository semRepo;
    @Autowired private SectionJpaRepository secRepo;
    @Autowired private SubjectJpaRepository subjectRepo;
    @Autowired private TeacherJpaRepository teacherRepo;
    @Autowired private FacultyAssignmentJpaRepository assignmentRepo;
    @Autowired private ClassroomJpaRepository classroomRepo;
    @Autowired private PeriodConfigurationJpaRepository periodRepo;
    @Autowired private StudentJpaRepository studentRepo;
    @Autowired private StudentEnrollmentJpaRepository enrollmentRepo;
    @Autowired private UserJpaRepository userRepo;
    @Autowired private RoleJpaRepository roleRepo;
    @Autowired private PasswordEncoder passwordEncoder;

    private TeacherEntity t1;
    private TeacherEntity t2;
    private StudentEntity student;
    private SubjectEntity s1;
    private SubjectEntity s2;
    private TimetableEntryEntity entry1;
    private TimetableEntryEntity entry2;
    private LocalDate pastMonday;

    @BeforeEach
    void setup() {
        DepartmentEntity dept = deptRepo.findByCode(new DepartmentCode("ADJ")).orElseGet(() ->
                deptRepo.save(new DepartmentEntity(UUID.randomUUID(), new DepartmentCode("ADJ"), "Adjustment Dept", true)));
        AcademicYearEntity year = yearRepo.findAll().stream().findFirst().orElseGet(() ->
                yearRepo.save(new AcademicYearEntity(UUID.randomUUID(), "2026-27",
                        new AcademicPeriodEmbeddable(new AcademicPeriod(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31))), true)));
        SemesterEntity sem = semRepo.findAll().stream().findFirst().orElseGet(() ->
                semRepo.save(new SemesterEntity(UUID.randomUUID(), year, (short) 3, year.getPeriod(), true)));
        SectionEntity sec = secRepo.save(new SectionEntity(UUID.randomUUID(), dept, sem, "S" + UUID.randomUUID().toString().substring(0, 4), true));

        s1 = subjectRepo.save(new SubjectEntity(UUID.randomUUID(), new SubjectCode("AD" + UUID.randomUUID().toString().substring(0, 4).toUpperCase()), "Algorithms", (short) 4, SubjectType.THEORY, true));
        s2 = subjectRepo.save(new SubjectEntity(UUID.randomUUID(), new SubjectCode("DB" + UUID.randomUUID().toString().substring(0, 4).toUpperCase()), "Databases", (short) 4, SubjectType.THEORY, true));

        String suffix = UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        t1 = teacherRepo.save(new TeacherEntity(UUID.randomUUID(), new FacultyId("F1" + suffix), "Alice", "Prof",
                new EmailAddress("f1" + suffix + "@smartcampus.edu"), "+919000010001", dept, "Prof", TeacherStatus.ACTIVE));
        t2 = teacherRepo.save(new TeacherEntity(UUID.randomUUID(), new FacultyId("F2" + suffix), "Bob", "Prof",
                new EmailAddress("f2" + suffix + "@smartcampus.edu"), "+919000010002", dept, "Prof", TeacherStatus.ACTIVE));

        RoleEntity trRole = roleRepo.findByName(UserRole.TEACHER).orElseThrow();
        RoleEntity stRole = roleRepo.findByName(UserRole.STUDENT).orElseThrow();
        userRepo.save(new UserEntity(UUID.randomUUID(), t1.getFacultyId().value(), passwordEncoder.encode("Pass#2026!"), AccountStatus.ACTIVE, false, null, t1.getId(), Set.of(trRole)));
        userRepo.save(new UserEntity(UUID.randomUUID(), t2.getFacultyId().value(), passwordEncoder.encode("Pass#2026!"), AccountStatus.ACTIVE, false, null, t2.getId(), Set.of(trRole)));

        student = studentRepo.save(new StudentEntity(UUID.randomUUID(), new StudentUsn("1XX26AD" + suffix.substring(0, 3)), "Stu", "One",
                LocalDate.of(2005, 1, 1), new EmailAddress("st" + suffix + "@smartcampus.edu"), "+919000010003", StudentStatus.ACTIVE));
        enrollmentRepo.save(new StudentEnrollmentEntity(UUID.randomUUID(), student, dept, year, sem, sec, LocalDate.of(2026, 1, 1), null, true));
        userRepo.save(new UserEntity(UUID.randomUUID(), student.getUsn().value(), passwordEncoder.encode("Pass#2026!"), AccountStatus.ACTIVE, false, student.getId(), null, Set.of(stRole)));

        FacultyAssignmentEntity a1 = assignmentRepo.save(new FacultyAssignmentEntity(UUID.randomUUID(), t1, s1, dept, sec, year, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31), true));
        FacultyAssignmentEntity a2 = assignmentRepo.save(new FacultyAssignmentEntity(UUID.randomUUID(), t2, s2, dept, sec, year, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31), true));

        ClassroomEntity room = classroomRepo.save(new ClassroomEntity(
                UUID.randomUUID(), "CR-" + suffix, "Room", "Main", RoomType.CLASSROOM, 60, true));
        List<PeriodConfigurationEntity> periods = periodRepo.findByActiveTrueOrderByDisplayOrderAsc().stream()
                .filter(p -> p.getPeriodType() == PeriodType.TEACHING).toList();
        PeriodConfigurationEntity p1 = !periods.isEmpty() ? periods.get(0)
                : periodRepo.save(new PeriodConfigurationEntity(UUID.randomUUID(), 1, "Period 1", LocalTime.of(9, 0), LocalTime.of(10, 0), PeriodType.TEACHING, 1, true));
        PeriodConfigurationEntity p2 = periods.size() > 1 ? periods.get(1)
                : periodRepo.save(new PeriodConfigurationEntity(UUID.randomUUID(), 2, "Period 2", LocalTime.of(10, 0), LocalTime.of(11, 0), PeriodType.TEACHING, 2, true));

        var draft = timetableService.createDraft(new CreateTimetableRequest(
                year.getId(), dept.getId(), sem.getId(), sec.getId(),
                LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31), null), "ADMIN01");
        var e1Dto = timetableService.addEntry(draft.id(), new UpsertEntryRequest(
                DayOfWeek.MONDAY, p1.getId(), s1.getId(), a1.getId(), room.getId(), ClassType.LECTURE, null), "ADMIN01");
        var e2Dto = timetableService.addEntry(draft.id(), new UpsertEntryRequest(
                DayOfWeek.MONDAY, p2.getId(), s2.getId(), a2.getId(), room.getId(), ClassType.LECTURE, null), "ADMIN01");
        timetableService.publish(draft.id(), "ADMIN01");

        entry1 = entryRepo.findById(e1Dto.id()).orElseThrow();
        entry2 = entryRepo.findById(e2Dto.id()).orElseThrow();
        pastMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (pastMonday.isAfter(LocalDate.now().minusDays(1))) {
            pastMonday = pastMonday.minusWeeks(1);
        }
    }

    @Test
    void periodExchangeSubstituteAttendanceAttributionAndOriginalTimetablePreservation() {
        adjustmentService.updatePolicy(new UpdateAdjustmentPolicyRequest(AdjustmentApprovalMode.MUTUAL_ONLY, false, 1), "ADMIN01");

        long outboxBefore = outboxRepo.count();
        ClassAdjustmentDto req = adjustmentService.createFacultyRequest(new CreateAdjustmentRequest(
                AdjustmentType.TEMPORARY_SUBSTITUTE, entry1.getId(), pastMonday, t2.getId(),
                null, null, null, s2.getId(), null, 1, "Attending seminar"
        ), t1.getId(), t1.getFacultyId().value());
        assertThat(req.requestStatus()).isEqualTo(AdjustmentStatus.PENDING);

        // Duplicate pending request prevented
        assertThatThrownBy(() -> adjustmentService.createFacultyRequest(new CreateAdjustmentRequest(
                AdjustmentType.TEMPORARY_SUBSTITUTE, entry1.getId(), pastMonday, t2.getId(),
                null, null, null, s2.getId(), null, 1, "Duplicate"
        ), t1.getId(), t1.getFacultyId().value()))
                .isInstanceOf(ResponseStatusException.class);

        // Unauthorized acceptance by t1 blocked
        assertThatThrownBy(() -> adjustmentService.acceptRequest(req.id(), t1.getId(), t1.getFacultyId().value(), "Self"))
                .isInstanceOf(ResponseStatusException.class);

        // Accepted by receiving teacher t2
        ClassAdjustmentDto accepted = adjustmentService.acceptRequest(req.id(), t2.getId(), t2.getFacultyId().value(), "Covered");
        assertThat(accepted.requestStatus()).isEqualTo(AdjustmentStatus.ACCEPTED);
        assertThat(outboxRepo.count()).isGreaterThan(outboxBefore);

        // Student timetable shows adjusted slot while base weekly TimetableEntryEntity remains unchanged
        var stuTt = portalTimetableService.getStudentSchedule(student.getId(), pastMonday);
        assertThat(stuTt.slots().stream().anyMatch(s -> s.adjusted() && s.subjectCode().equals(s2.getCode().value()))).isTrue();
        assertThat(entryRepo.findById(entry1.getId()).orElseThrow().getSubject().getId()).isEqualTo(s1.getId());

        // Original replaced lecturer t1 is denied attendance; covering lecturer t2 is authorized & attributed to s2
        assertThatThrownBy(() -> attendanceService.openOrCreateSession(
                new CreateSessionRequest(entry1.getId(), pastMonday), t1.getId(), t1.getFacultyId().value()))
                .isInstanceOf(ResponseStatusException.class);

        var session = attendanceService.openOrCreateSession(
                new CreateSessionRequest(entry1.getId(), pastMonday), t2.getId(), t2.getFacultyId().value());
        assertThat(session.session().subjectCode()).isEqualTo(s2.getCode().value());
        assertThat(session.session().facultyId()).isEqualTo(t2.getFacultyId().value());
    }

    @Test
    void periodExchangeRejectAndWithdrawFlows() {
        ClassAdjustmentDto ex = adjustmentService.createFacultyRequest(new CreateAdjustmentRequest(
                AdjustmentType.PERIOD_EXCHANGE, entry1.getId(), pastMonday, t2.getId(),
                entry2.getId(), pastMonday, null, null, null, 1, "Swap P1 and P2"
        ), t1.getId(), t1.getFacultyId().value());
        ClassAdjustmentDto rejected = adjustmentService.rejectRequest(ex.id(), t2.getId(), t2.getFacultyId().value(), "Busy");
        assertThat(rejected.requestStatus()).isEqualTo(AdjustmentStatus.REJECTED);

        ClassAdjustmentDto sub = adjustmentService.createFacultyRequest(new CreateAdjustmentRequest(
                AdjustmentType.TEMPORARY_SUBSTITUTE, entry1.getId(), pastMonday, t2.getId(),
                null, null, null, null, null, 1, "Cancel test"
        ), t1.getId(), t1.getFacultyId().value());
        ClassAdjustmentDto withdrawn = adjustmentService.withdrawRequest(sub.id(), t1.getId(), t1.getFacultyId().value());
        assertThat(withdrawn.requestStatus()).isEqualTo(AdjustmentStatus.CANCELLED);
    }
}
