package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.RoomType;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportJobDetailDto;
import com.smartcampus.timetable.dto.IntelligentImportDtos.UpdateImportEntryRequest;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableSummaryDto;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.service.importer.ImagePreprocessingService;
import com.smartcampus.timetable.service.importer.IntelligentTimetableImportService;
import com.smartcampus.timetable.service.importer.SecureTimetableFileService;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class IntelligentTimetableImportTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private IntelligentTimetableImportService importService;
    @Autowired private ImagePreprocessingService imageService;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private DepartmentJpaRepository deptRepo;
    @Autowired private AcademicYearJpaRepository yearRepo;
    @Autowired private SemesterJpaRepository semRepo;
    @Autowired private SectionJpaRepository secRepo;
    @Autowired private SubjectJpaRepository subjectRepo;
    @Autowired private TeacherJpaRepository teacherRepo;
    @Autowired private FacultyAssignmentJpaRepository assignmentRepo;
    @Autowired private ClassroomJpaRepository classroomRepo;
    @Autowired private PeriodConfigurationJpaRepository periodRepo;
    @Autowired private com.smartcampus.timetable.persistence.repository.TimetableImportJobJpaRepository jobRepo;

    private AcademicYearEntity year;
    private DepartmentEntity dept;
    private SemesterEntity sem;
    private SectionEntity sec;
    private SubjectEntity subj;
    private FacultyAssignmentEntity assignment;
    private ClassroomEntity classroom;
    private PeriodConfigurationEntity p1;
    private PeriodConfigurationEntity p2;

    @BeforeEach
    void setupAcademicFixtures() {
        dept = deptRepo.findAll().stream().findFirst().orElseGet(() ->
                deptRepo.save(new DepartmentEntity(UUID.randomUUID(), new DepartmentCode("CSE"), "Computer Science", true)));
        year = yearRepo.findAll().stream().findFirst().orElseGet(() ->
                yearRepo.save(new AcademicYearEntity(UUID.randomUUID(), "2026-27",
                        new AcademicPeriodEmbeddable(new AcademicPeriod(LocalDate.of(2026, 8, 1), LocalDate.of(2027, 5, 31))), true)));
        sem = semRepo.findAll().stream().findFirst().orElseGet(() ->
                semRepo.save(new SemesterEntity(UUID.randomUUID(), year, (short) 3, year.getPeriod(), true)));
        sec = secRepo.findAll().stream().findFirst().orElseGet(() ->
                secRepo.save(new SectionEntity(UUID.randomUUID(), dept, sem, "A", true)));
        subj = subjectRepo.findByCode(new SubjectCode("CS301")).orElseGet(() ->
                subjectRepo.save(new SubjectEntity(UUID.randomUUID(), new SubjectCode("CS301"), "Java Programming", (short) 4, SubjectType.THEORY, true)));
        TeacherEntity teacher = teacherRepo.findAll().stream().findFirst().orElseGet(() ->
                teacherRepo.save(new TeacherEntity(UUID.randomUUID(), new FacultyId("FAC01"), "Rao", "Prof",
                        new EmailAddress("rao@smartcampus.edu"), "+919000000001", dept, "Associate Professor", TeacherStatus.ACTIVE)));
        assignment = assignmentRepo.findBySectionIdAndActiveTrue(sec.getId()).stream()
                .findFirst().orElseGet(() ->
                        assignmentRepo.save(new FacultyAssignmentEntity(UUID.randomUUID(), teacher, subj, dept, sec, year,
                                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(), true)));
        classroom = classroomRepo.findAll().stream().findFirst().orElseGet(() ->
                classroomRepo.save(new ClassroomEntity(UUID.randomUUID(), "CR-101", "Room 101", "Block A", RoomType.CLASSROOM, 60, true)));
        p1 = periodRepo.findByActiveTrueOrderByDisplayOrderAsc().stream().findFirst().orElseGet(() ->
                periodRepo.save(new PeriodConfigurationEntity(UUID.randomUUID(), 1, "Period 1", LocalTime.of(9, 0), LocalTime.of(10, 0), PeriodType.TEACHING, 1, true)));
        p2 = periodRepo.findByActiveTrueOrderByDisplayOrderAsc().stream()
                .filter(p -> p.getPeriodNumber() == 2).findFirst().orElseGet(() ->
                        periodRepo.save(new PeriodConfigurationEntity(UUID.randomUUID(), 2, "Period 2", LocalTime.of(10, 0), LocalTime.of(11, 0), PeriodType.TEACHING, 2, true)));
    }

    private byte[] buildDigitalPdfBytes(List<String> lines, int pages) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (int p = 0; p < pages; p++) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(font, 11);
                    cs.newLineAtOffset(40, 740);
                    for (String line : lines) {
                        cs.showText(line);
                        cs.newLineAtOffset(0, -18);
                    }
                    cs.endText();
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private byte[] buildImageBytes(String format) throws Exception {
        if ("webp".equalsIgnoreCase(format)) {
            // Minimal valid 1x1 VP8L lossless WebP payload for TwelveMonkeys ImageIO decoding test
            return java.util.Base64.getDecoder().decode("UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=");
        }
        BufferedImage img = new BufferedImage(120, 60, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 120, 60);
        g.setColor(Color.BLACK);
        g.drawString("MON P1 CS301", 10, 30);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        boolean written = ImageIO.write(img, format, out);
        assertThat(written).isTrue();
        return out.toByteArray();
    }

    @Test
    void extractsDigitalMultiPagePdfResolvesUnrecognizedAndPublishesAtomically() throws Exception {
        byte[] pdf = buildDigitalPdfBytes(List.of(
                "SmartCampus Institute of Technology",
                "Department of CSE | Semester 3 | Section A | 2026-27",
                "MONDAY | P1 | 09:00-10:00 | CS301 | FAC01 | CR-101 | LECTURE",
                "TUESDAY | P2 | 10:00-11:00 | UNKNOWN99 | FAC01 | CR-101 | LECTURE",
                "WEDNESDAY | P3 | 13:00-14:00 | LUNCH BREAK | - | - | BREAK"
        ), 2);

        MockMultipartFile file = new MockMultipartFile("file", "cse-sem3.pdf", "application/pdf", pdf);
        ImportJobDetailDto detail = importService.submitImportJob(
                file, year.getId(), dept.getId(), sem.getId(), sec.getId(),
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(),
                "1", "ADMIN01", true
        );

        assertThat(detail.job().pageCount()).isEqualTo(2);
        assertThat(detail.job().extractionMethod()).isEqualTo("PDF_TEXT");
        assertThat(detail.job().jobStatus()).isEqualTo(ImportJobStatus.REVIEW_REQUIRED);
        assertThat(detail.entries()).hasSize(3);
        assertThat(detail.entries().get(0).matchStatus()).isEqualTo(ImportMatchStatus.EXACT_MATCH);
        assertThat(detail.entries().get(1).matchStatus()).isEqualTo(ImportMatchStatus.UNRECOGNIZED);
        assertThat(detail.entries().get(2).matchStatus()).isEqualTo(ImportMatchStatus.BREAK_IGNORED);

        // Uncertain extraction cannot silently publish
        try {
            importService.publishJob(detail.job().id(), "ADMIN01");
            org.junit.jupiter.api.Assertions.fail("Expected publication block for unrecognized entry");
        } catch (ResponseStatusException ex) {
            assertThat(ex.getStatusCode().value()).isEqualTo(400);
        }

        // Resolve unrecognized row and save alias
        ImportJobDetailDto resolved = importService.updateEntry(
                detail.job().id(),
                detail.entries().get(1).id(),
                new UpdateImportEntryRequest(
                        DayOfWeek.TUESDAY, p2.getId(), subj.getId(), assignment.getId(),
                        classroom.getId(), ClassType.LECTURE, false, 1, true, false
                ),
                "ADMIN01"
        );
        assertThat(resolved.job().jobStatus()).isEqualTo(ImportJobStatus.READY_TO_PUBLISH);

        TimetableSummaryDto published = importService.publishJob(detail.job().id(), "ADMIN01");
        assertThat(published.entryCount()).isEqualTo(2);
        assertThat(importService.getJobDetail(detail.job().id()).job().jobStatus()).isEqualTo(ImportJobStatus.PUBLISHED);
    }

    @Test
    void decodesPngJpegWebpPreprocessesAndHandlesUnsupportedAndCorruptedFiles() throws Exception {
        for (String fmt : List.of("png", "jpeg", "webp")) {
            byte[] imgBytes = buildImageBytes(fmt);
            BufferedImage decoded = imageService.decodeImage(imgBytes);
            BufferedImage rotated = imageService.rotate(decoded, 90);
            BufferedImage binary = imageService.preprocessForOcr(rotated);
            assertThat(binary.getWidth()).isGreaterThan(0);
            assertThat(binary.getHeight()).isGreaterThan(0);
        }

        // Corrupted / unsupported file rejected by magic-byte check
        MockMultipartFile corrupted = new MockMultipartFile("file", "bad.pdf", "application/pdf", "NOT_A_PDF".getBytes(StandardCharsets.UTF_8));
        try {
            importService.submitImportJob(corrupted, null, null, null, null, null, null, null, "ADMIN01", true);
            org.junit.jupiter.api.Assertions.fail("Expected 415 Unsupported Media Type");
        } catch (ResponseStatusException ex) {
            assertThat(ex.getStatusCode().value()).isEqualTo(415);
        }

        // CSV formula injection sanitized
        assertThat(SecureTimetableFileService.sanitizeCsvFormula("=CMD('calc')")).startsWith("'");
    }

    @Test
    void enforcesAdminAuthorizationAndJobCancellation() throws Exception {
        RoleEntity studentRole = roleRepository.findByName(UserRole.STUDENT).orElseThrow();
        UserEntity studentUser = userRepository.findByLoginIdentifier("1XX26IMP01").orElseGet(() ->
                userRepository.save(new UserEntity(UUID.randomUUID(), "1XX26IMP01", passwordEncoder.encode("Pass#2026!"),
                        AccountStatus.ACTIVE, false, null, null, Set.of(studentRole))));
        SmartCampusUserDetails studentDetails = new SmartCampusUserDetails(studentUser);

        MockMultipartFile csv = new MockMultipartFile("file", "tt.csv", "text/csv", "MONDAY,P1,09:00-10:00,CS301,FAC01,CR-101,LECTURE".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/v1/admin/timetables/intelligent-import/jobs")
                        .file(csv)
                        .with(user(studentDetails)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/timetables/intelligent-import/jobs").with(user(studentDetails)))
                .andExpect(status().isForbidden());

        ImportJobDetailDto job = importService.submitImportJob(
                csv, year.getId(), dept.getId(), sem.getId(), sec.getId(),
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(),
                null, "ADMIN01", true
        );
        ImportJobDetailDto cancelled = importService.cancelJob(job.job().id(), "ADMIN01");
        assertThat(cancelled.job().jobStatus()).isEqualTo(ImportJobStatus.CANCELLED);
    }

    @Test
    void recoversInterruptedJobsRetriesAsyncWithoutRaceAndParsesMultilineTimes() throws Exception {
        java.time.LocalTime[] morning = com.smartcampus.timetable.service.importer.TimetableTextParser
                .parseTimeRange("9:00 A.M\nTo\n9:55 A.M");
        assertThat(morning).containsExactly(java.time.LocalTime.of(9, 0), java.time.LocalTime.of(9, 55));

        java.time.LocalTime[] afternoon = com.smartcampus.timetable.service.importer.TimetableTextParser
                .parseTimeRange("2:00 P.M.\n1o\n2:55 P.M.");
        assertThat(afternoon).containsExactly(java.time.LocalTime.of(14, 0), java.time.LocalTime.of(14, 55));

        MockMultipartFile csv = new MockMultipartFile(
                "file", "async-tt.csv", "text/csv",
                "MONDAY,P1,09:00-10:00,CS301,FAC01,CR-101,LECTURE".getBytes(StandardCharsets.UTF_8));
        ImportJobDetailDto submitted = importService.submitImportJob(
                csv, year.getId(), dept.getId(), sem.getId(), sec.getId(),
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(),
                null, "ADMIN01", false
        );

        ImportJobDetailDto current = submitted;
        for (int i = 0; i < 30 && (current.job().jobStatus() == ImportJobStatus.UPLOADED
                || current.job().jobStatus() == ImportJobStatus.PROCESSING); i++) {
            Thread.sleep(100);
            current = importService.getJobDetail(submitted.job().id());
        }
        assertThat(current.job().jobStatus()).isEqualTo(ImportJobStatus.READY_TO_PUBLISH);
        assertThat(current.job().progressPercent()).isEqualTo(100);

        // Retry asynchronously and verify transaction boundary commits before worker runs
        ImportJobDetailDto retried = importService.retryJob(submitted.job().id(), "ADMIN01");
        for (int i = 0; i < 30 && (retried.job().jobStatus() == ImportJobStatus.UPLOADED
                || retried.job().jobStatus() == ImportJobStatus.PROCESSING); i++) {
            Thread.sleep(100);
            retried = importService.getJobDetail(submitted.job().id());
        }
        assertThat(retried.job().jobStatus()).isEqualTo(ImportJobStatus.READY_TO_PUBLISH);

        // Simulate a job left in PROCESSING at 15% from a prior crashed JVM
        var entity = jobRepo.findById(submitted.job().id()).orElseThrow();
        entity.setJobStatus(ImportJobStatus.PROCESSING);
        entity.setProgressPercent(15);
        entity.setExtractionMethod(null);
        jobRepo.save(entity);

        importService.recoverInterruptedJobsOnStartup();
        ImportJobDetailDto recovered = importService.getJobDetail(submitted.job().id());
        assertThat(recovered.job().jobStatus()).isEqualTo(ImportJobStatus.FAILED);
        assertThat(recovered.job().errorCode()).isEqualTo("EXTRACTION_INTERRUPTED");
    }

    @Test
    void groupsMissingRecordsPreventsSimilarCodeAutoMatchBulkResolvesAndRevalidatesWithoutOcr() throws Exception {
        SectionEntity secB = secRepo.save(new SectionEntity(UUID.randomUUID(), dept, sem, "B", true));
        // CS301 exists in DB; 1BCS301 must NOT auto-match CS301 despite code similarity
        MockMultipartFile csv = new MockMultipartFile(
                "file",
                "phase64-resolution.csv",
                "text/csv",
                ("WEDNESDAY,P1,09:00-10:00,1BCS301,FAC01,ROOM-999,LECTURE\n"
                        + "THURSDAY,P1,09:00-10:00,1BCS301,FAC01,ROOM-999,LECTURE\n")
                        .getBytes(StandardCharsets.UTF_8)
        );
        ImportJobDetailDto initial = importService.submitImportJob(
                csv, year.getId(), dept.getId(), sem.getId(), secB.getId(),
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(),
                null, "ADMIN01", true
        );

        assertThat(initial.job().jobStatus()).isEqualTo(ImportJobStatus.REVIEW_REQUIRED);
        assertThat(initial.entries()).hasSize(2);
        assertThat(initial.entries()).allMatch(e -> e.subjectId() == null);
        assertThat(initial.resolutionSummary().missingSubjects()).hasSize(1);
        assertThat(initial.resolutionSummary().missingSubjects().get(0).rawValue()).isEqualTo("1BCS301");
        assertThat(initial.resolutionSummary().missingSubjects().get(0).occurrenceCount()).isEqualTo(2);
        assertThat(initial.resolutionSummary().missingClassrooms()).hasSize(1);
        assertThat(initial.resolutionSummary().missingClassrooms().get(0).rawValue()).isEqualTo("ROOM-999");

        // Bulk-link ROOM-999 to existing classroom CR-101
        ImportJobDetailDto afterRoomBulk = importService.bulkResolve(
                initial.job().id(),
                new com.smartcampus.timetable.dto.IntelligentImportDtos.BulkResolveRequest(
                        "CLASSROOM", "ROOM-999", classroom.getId(), null, true),
                "ADMIN01"
        );
        assertThat(afterRoomBulk.resolutionSummary().missingClassrooms()).isEmpty();

        // Register 1BCS301 + FacultyAssignment, then revalidate without re-running OCR
        SubjectEntity newSubj = subjectRepo.save(new SubjectEntity(
                UUID.randomUUID(), new SubjectCode("1BCS301"), "Principles of Data Science",
                (short) 4, SubjectType.THEORY, true));
        assignmentRepo.save(new FacultyAssignmentEntity(
                UUID.randomUUID(), teacherRepo.findAll().get(0), newSubj, dept, secB, year,
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(), true));

        ImportJobDetailDto revalidated = importService.revalidateJob(initial.job().id(), "ADMIN01");
        assertThat(revalidated.job().jobStatus()).isEqualTo(ImportJobStatus.READY_TO_PUBLISH);
        assertThat(revalidated.resolutionSummary().resolvedCount()).isEqualTo(2);
        assertThat(revalidated.resolutionSummary().missingCount()).isEqualTo(0);

        TimetableSummaryDto published = importService.publishJob(initial.job().id(), "ADMIN01");
        assertThat(published.entryCount()).isEqualTo(2);
    }
}
