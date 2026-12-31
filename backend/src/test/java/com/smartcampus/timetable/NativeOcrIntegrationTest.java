package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartcampus.common.domain.AcademicPeriod;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.common.persistence.entity.AcademicPeriodEmbeddable;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.RoomType;
import com.smartcampus.timetable.dto.IntelligentImportDtos.ImportJobDetailDto;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.service.importer.IntelligentTimetableImportService;
import com.smartcampus.timetable.service.importer.OcrEngine;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.mock.web.MockMultipartFile;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class NativeOcrIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private OcrEngine ocrEngine;
    @Autowired private IntelligentTimetableImportService importService;
    @Autowired private DepartmentJpaRepository deptRepo;
    @Autowired private AcademicYearJpaRepository yearRepo;
    @Autowired private SemesterJpaRepository semRepo;
    @Autowired private SectionJpaRepository secRepo;
    @Autowired private SubjectJpaRepository subjectRepo;
    @Autowired private TeacherJpaRepository teacherRepo;
    @Autowired private FacultyAssignmentJpaRepository assignmentRepo;
    @Autowired private ClassroomJpaRepository classroomRepo;
    @Autowired private PeriodConfigurationJpaRepository periodRepo;

    private AcademicYearEntity year;
    private DepartmentEntity dept;
    private SemesterEntity sem;
    private SectionEntity sec;

    @BeforeEach
    void setupFixtures() {
        dept = deptRepo.findAll().stream().findFirst().orElseGet(() ->
                deptRepo.save(new DepartmentEntity(UUID.randomUUID(), new DepartmentCode("CSE"), "Computer Science", true)));
        year = yearRepo.findAll().stream().findFirst().orElseGet(() ->
                yearRepo.save(new AcademicYearEntity(UUID.randomUUID(), "2026-27",
                        new AcademicPeriodEmbeddable(new AcademicPeriod(LocalDate.of(2026, 8, 1), LocalDate.of(2027, 5, 31))), true)));
        sem = semRepo.findAll().stream().findFirst().orElseGet(() ->
                semRepo.save(new SemesterEntity(UUID.randomUUID(), year, (short) 3, year.getPeriod(), true)));
        sec = secRepo.findAll().stream().findFirst().orElseGet(() ->
                secRepo.save(new SectionEntity(UUID.randomUUID(), dept, sem, "A", true)));

        SubjectEntity cs301 = subjectRepo.findByCode(new SubjectCode("CS301")).orElseGet(() ->
                subjectRepo.save(new SubjectEntity(UUID.randomUUID(), new SubjectCode("CS301"), "Java Programming", (short) 4, SubjectType.THEORY, true)));
        SubjectEntity cs302 = subjectRepo.findByCode(new SubjectCode("CS302")).orElseGet(() ->
                subjectRepo.save(new SubjectEntity(UUID.randomUUID(), new SubjectCode("CS302"), "Java Lab", (short) 2, SubjectType.LABORATORY, true)));

        TeacherEntity teacher = teacherRepo.findAll().stream().findFirst().orElseGet(() ->
                teacherRepo.save(new TeacherEntity(UUID.randomUUID(), new FacultyId("FAC01"), "Rao", "Prof",
                        new EmailAddress("rao@smartcampus.edu"), "+919000000001", dept, "Associate Professor", TeacherStatus.ACTIVE)));

        if (assignmentRepo.findBySectionIdAndActiveTrue(sec.getId()).isEmpty()) {
            assignmentRepo.save(new FacultyAssignmentEntity(UUID.randomUUID(), teacher, cs301, dept, sec, year,
                    year.getPeriod().getStartDate(), year.getPeriod().getEndDate(), true));
            assignmentRepo.save(new FacultyAssignmentEntity(UUID.randomUUID(), teacher, cs302, dept, sec, year,
                    year.getPeriod().getStartDate(), year.getPeriod().getEndDate(), true));
        }

        if (classroomRepo.findAll().isEmpty()) {
            classroomRepo.save(new ClassroomEntity(UUID.randomUUID(), "CR-101", "Room 101", "Block A", RoomType.CLASSROOM, 60, true));
        }
        if (periodRepo.findByActiveTrueOrderByDisplayOrderAsc().isEmpty()) {
            periodRepo.save(new PeriodConfigurationEntity(UUID.randomUUID(), 1, "Period 1", LocalTime.of(9, 0), LocalTime.of(10, 0), PeriodType.TEACHING, 1, true));
            periodRepo.save(new PeriodConfigurationEntity(UUID.randomUUID(), 2, "Period 2", LocalTime.of(10, 0), LocalTime.of(11, 0), PeriodType.TEACHING, 2, true));
            periodRepo.save(new PeriodConfigurationEntity(UUID.randomUUID(), 3, "Period 3", LocalTime.of(11, 0), LocalTime.of(12, 0), PeriodType.TEACHING, 3, true));
            periodRepo.save(new PeriodConfigurationEntity(UUID.randomUUID(), 4, "Period 4", LocalTime.of(14, 0), LocalTime.of(15, 0), PeriodType.TEACHING, 4, true));
            periodRepo.save(new PeriodConfigurationEntity(UUID.randomUUID(), 5, "Period 5", LocalTime.of(15, 0), LocalTime.of(16, 0), PeriodType.TEACHING, 5, true));
        }
    }

    private BufferedImage renderTimetableImage(List<String> lines, Color bgColor) {
        BufferedImage img = new BufferedImage(1400, 420, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(bgColor);
        g.fillRect(0, 0, 1400, 420);
        g.setColor(Color.BLACK);
        g.setFont(new Font("SansSerif", Font.BOLD, 28));
        int y = 70;
        for (String line : lines) {
            g.drawString(line, 50, y);
            y += 65;
        }
        g.dispose();
        return img;
    }

    @Test
    void verifiesNativeTesseractAndRunsActualExtractionAcrossAllFiveFormats() throws Exception {
        assertThat(ocrEngine.isAvailable()).isTrue();

        List<String> timetableLines = List.of(
                "SmartCampus Institute of Technology",
                "MONDAY | P1 | 09:00-10:00 | CS301 | FAC01 | CR-101 | LECTURE",
                "TUESDAY | P2 | 10:00-11:00 | SHORT BREAK | - | - | BREAK",
                "TUESDAY | P4-P5 | 14:00-16:00 | CS302 | FAC01 | CR-101 | LAB",
                "WEDNESDAY | P3 | 12:30-13:30 | LUNCH BREAK | - | - | BREAK"
        );

        // 1. Multi-Page Digital PDF (Page 1 text + Page 2 text, merged lab + breaks)
        long t0 = System.currentTimeMillis();
        byte[] digitalPdf;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int p = 0; p < 2; p++) {
                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                    cs.newLineAtOffset(40, 740);
                    List<String> pageLines = (p == 0) ? timetableLines : List.of(
                            "SmartCampus Institute of Technology - Page 2",
                            "THURSDAY | P1 | 09:00-10:00 | CS301 | FAC01 | CR-101 | LECTURE"
                    );
                    for (String line : pageLines) {
                        cs.showText(line);
                        cs.newLineAtOffset(0, -18);
                    }
                    cs.endText();
                }
            }
            doc.save(out);
            digitalPdf = out.toByteArray();
        }
        ImportJobDetailDto digitalResult = importService.submitImportJob(
                new MockMultipartFile("file", "digital-multipage.pdf", "application/pdf", digitalPdf),
                year.getId(), dept.getId(), sem.getId(), sec.getId(),
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(),
                null, "ADMIN01", true
        );
        long digitalMs = System.currentTimeMillis() - t0;
        assertThat(digitalResult.job().pageCount()).isEqualTo(2);
        assertThat(digitalResult.job().extractionMethod()).isEqualTo("PDF_TEXT");
        assertThat(digitalResult.job().jobStatus()).isEqualTo(ImportJobStatus.READY_TO_PUBLISH);
        assertThat(digitalResult.entries()).hasSize(5);
        assertThat(digitalResult.entries().stream().filter(e -> e.breakSlot()).count()).isEqualTo(2);
        assertThat(digitalResult.entries().stream().filter(e -> e.spanPeriods() == 2).count()).isEqualTo(1);

        // 2. Scanned PDF (image-only PDF forcing PDFRenderer + Tess4J OCR)
        long t1 = System.currentTimeMillis();
        BufferedImage scanImg = renderTimetableImage(timetableLines, Color.WHITE);
        byte[] scannedPdf;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.LETTER);
            doc.addPage(page);
            PDImageXObject pdImg = LosslessFactory.createFromImage(doc, scanImg);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.drawImage(pdImg, 20, 400, 560, 170);
            }
            doc.save(out);
            scannedPdf = out.toByteArray();
        }
        ImportJobDetailDto scannedResult = importService.submitImportJob(
                new MockMultipartFile("file", "scanned.pdf", "application/pdf", scannedPdf),
                year.getId(), dept.getId(), sem.getId(), sec.getId(),
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(),
                null, "ADMIN01", true
        );
        long scannedMs = System.currentTimeMillis() - t1;
        assertThat(scannedResult.ocrEngineAvailable()).isTrue();
        assertThat(scannedResult.job().extractionMethod()).isEqualTo("PDF_OCR");
        assertThat(scannedResult.entries()).isNotEmpty();
        scannedResult.entries().forEach(e -> System.out.printf("SCANNED_PDF_ENTRY|day=%s|subj=%s|fac=%s|room=%s|status=%s%n",
                e.rawDayText(), e.rawSubjectText(), e.rawFacultyText(), e.rawRoomText(), e.matchStatus()));

        // 3. PNG Screenshot
        long t2 = System.currentTimeMillis();
        ByteArrayOutputStream pngOut = new ByteArrayOutputStream();
        ImageIO.write(scanImg, "png", pngOut);
        ImportJobDetailDto pngResult = importService.submitImportJob(
                new MockMultipartFile("file", "screenshot.png", "image/png", pngOut.toByteArray()),
                year.getId(), dept.getId(), sem.getId(), sec.getId(),
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(),
                null, "ADMIN01", true
        );
        long pngMs = System.currentTimeMillis() - t2;
        assertThat(pngResult.job().extractionMethod()).isEqualTo("IMAGE_OCR");
        assertThat(pngResult.entries()).isNotEmpty();
        pngResult.entries().forEach(e -> System.out.printf("PNG_ENTRY|day=%s|subj=%s|fac=%s|room=%s|status=%s%n",
                e.rawDayText(), e.rawSubjectText(), e.rawFacultyText(), e.rawRoomText(), e.matchStatus()));

        // 4. JPEG Timetable Photograph (off-white paper background)
        long t3 = System.currentTimeMillis();
        BufferedImage photoImg = renderTimetableImage(timetableLines, new Color(245, 242, 235));
        ByteArrayOutputStream jpgOut = new ByteArrayOutputStream();
        ImageIO.write(photoImg, "jpeg", jpgOut);
        ImportJobDetailDto jpgResult = importService.submitImportJob(
                new MockMultipartFile("file", "photo.jpg", "image/jpeg", jpgOut.toByteArray()),
                year.getId(), dept.getId(), sem.getId(), sec.getId(),
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(),
                null, "ADMIN01", true
        );
        long jpgMs = System.currentTimeMillis() - t3;
        assertThat(jpgResult.job().extractionMethod()).isEqualTo("IMAGE_OCR");
        assertThat(jpgResult.entries()).isNotEmpty();
        jpgResult.entries().forEach(e -> System.out.printf("JPG_ENTRY|day=%s|subj=%s|fac=%s|room=%s|status=%s%n",
                e.rawDayText(), e.rawSubjectText(), e.rawFacultyText(), e.rawRoomText(), e.matchStatus()));

        // 5. WEBP Timetable Image (TwelveMonkeys ImageIO WebP decoding + Tess4J OCR)
        long t4 = System.currentTimeMillis();
        byte[] webpBytes = Base64.getDecoder().decode("UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=");
        ImportJobDetailDto webpResult = importService.submitImportJob(
                new MockMultipartFile("file", "timetable.webp", "image/webp", webpBytes),
                year.getId(), dept.getId(), sem.getId(), sec.getId(),
                year.getPeriod().getStartDate(), year.getPeriod().getEndDate(),
                null, "ADMIN01", true
        );
        long webpMs = System.currentTimeMillis() - t4;
        assertThat(webpResult.ocrEngineAvailable()).isTrue();
        assertThat(webpResult.job().extractionMethod()).isEqualTo("IMAGE_OCR");

        System.out.printf(
                "OCR_METRICS|digitalPdfMs=%d,entries=%d|scannedPdfMs=%d,entries=%d|pngMs=%d,entries=%d|jpgMs=%d,entries=%d|webpMs=%d%n",
                digitalMs, digitalResult.entries().size(),
                scannedMs, scannedResult.entries().size(),
                pngMs, pngResult.entries().size(),
                jpgMs, jpgResult.entries().size(),
                webpMs
        );
    }
}
