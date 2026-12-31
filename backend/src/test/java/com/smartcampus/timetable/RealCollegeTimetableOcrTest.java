package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.service.importer.DocumentLegendParser;
import com.smartcampus.timetable.service.importer.ImagePreprocessingService;
import com.smartcampus.timetable.service.importer.TableGridDetector;
import com.smartcampus.timetable.service.importer.Tess4JOcrEngine;
import com.smartcampus.timetable.service.importer.TimetableDocumentExtractor;
import com.smartcampus.timetable.service.importer.TimetableDocumentExtractor.ExtractionOutput;
import com.smartcampus.timetable.service.importer.TimetableTextParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Pure Java unit/integration benchmark against the real uploaded college timetable JPEG (if present in %TEMP%).
 * Requires no Spring context or Docker, and runs in a few seconds.
 */
class RealCollegeTimetableOcrTest {

    @Test
    void extractsGridCellsLegendAndSlotsFromRealUploadedCollegeTimetable() throws Exception {
        Path sample = Path.of(System.getenv("TEMP"), "smartcampus-timetable-imports", "f4c4342f-13cb-4af6-8c43-5c0e64598997.jpeg");
        if (!Files.exists(sample)) {
            sample = Path.of(System.getProperty("user.home"), "Downloads", "WhatsApp Image 2026-12-24 at 9.57.40 AM.jpeg");
        }
        assumeTrue(Files.exists(sample), "Real college timetable JPEG not present in TEMP or Downloads; skipping local benchmark");

        Tess4JOcrEngine ocr = new Tess4JOcrEngine("", "eng");
        assumeTrue(ocr.isAvailable(), "Native Tesseract OCR not available");

        ImagePreprocessingService imgSvc = new ImagePreprocessingService(4096);
        TableGridDetector grid = new TableGridDetector();
        TimetableTextParser textParser = new TimetableTextParser();
        DocumentLegendParser legendParser = new DocumentLegendParser();
        TimetableDocumentExtractor extractor = new TimetableDocumentExtractor(imgSvc, ocr, textParser, grid, legendParser, 8);

        byte[] bytes = Files.readAllBytes(sample);
        long startMs = System.currentTimeMillis();
        ExtractionOutput output = extractor.extract(ImportSourceFormat.JPEG, bytes, null);
        long elapsedMs = System.currentTimeMillis() - startMs;

        System.out.printf("REAL_TIMETABLE|elapsedMs=%d|method=%s|slots=%d|inst=%s|dept=%s|sem=%s|sec=%s%n",
                elapsedMs,
                output.extractionMethod(),
                output.slots().size(),
                output.metadata().institutionName(),
                output.metadata().departmentHint(),
                output.metadata().semesterHint(),
                output.metadata().sectionHint());
        output.slots().forEach(s -> System.out.printf(
                "SLOT|day=%s|p=%s|time=%s-%s|subj=%s|fac=%s|room=%s|type=%s|break=%s|span=%d%n",
                s.parsedDay(), s.rawPeriodText(), s.parsedStartTime(), s.parsedEndTime(),
                s.rawSubjectText(), s.rawFacultyText(), s.rawRoomText(), s.rawClassTypeText(),
                s.breakSlot(), s.spanPeriods()));

        assertThat(output.slots().size()).isGreaterThanOrEqualTo(25);
        assertThat(output.slots().stream().filter(s -> !s.breakSlot()).count()).isGreaterThanOrEqualTo(20);
        assertThat(output.slots().stream().anyMatch(s -> s.spanPeriods() >= 2)).isTrue();
        assertThat(output.slots().stream().anyMatch(s -> s.parsedDay() == java.time.DayOfWeek.SATURDAY)).isTrue();
        assertThat(output.slots().stream().anyMatch(s -> s.parsedStartTime() != null && s.parsedEndTime() != null)).isTrue();
        assertThat(output.slots().stream().noneMatch(s -> "or".equalsIgnoreCase(s.rawSubjectText()) || "PJ".equalsIgnoreCase(s.rawSubjectText()))).isTrue();
        assertThat(output.slots().stream().filter(s -> !s.breakSlot())
                .noneMatch(s -> TimetableTextParser.looksLikeTimeRange(s.rawSubjectText()))).isTrue();
        assertThat(output.slots().stream().anyMatch(s -> "COUNSELING".equals(s.rawClassTypeText()))).isTrue();
        assertThat(output.slots().stream().anyMatch(s -> "DEPARTMENT_ACTIVITY".equals(s.rawClassTypeText()))).isTrue();
        assertThat(output.slots().stream().anyMatch(s -> "COMMUNITY_PROJECT".equals(s.rawClassTypeText()))).isTrue();
        assertThat(output.slots().stream().anyMatch(s ->
                TimetableTextParser.splitFacultyTokens(s.rawFacultyText()).size() >= 2)).isTrue();

        var insights = extractor.extractDocumentInsights(ImportSourceFormat.JPEG, bytes, null);
        System.out.println("=== RAW HEADER ===\n" + insights.rawHeaderText());
        System.out.println("=== HEADER PERIODS ===");
        insights.headerPeriods().forEach(p -> System.out.printf("HP|num=%d|label=%s|type=%s|%s-%s|ord=%d%n",
                p.periodNumber(), p.label(), p.periodType(), p.startTime(), p.endTime(), p.displayOrder()));
        System.out.println("=== RAW LEGEND ===\n" + insights.rawLegendText());
        System.out.println("=== PARSED LEGEND ===");
        insights.legend().entries().forEach(e -> System.out.printf("LEG|code=%s|name=%s|staff=%s|lab=%s%n",
                e.courseCode(), e.courseName(), e.staffNames(), e.labVariant()));
        System.out.println("=== COUNSELLORS ===" + insights.legend().counsellors());
        System.out.println("=== STAFF INITIALS ===" + insights.legend().staffByInitials());

        // Inspect exact grid header cell OCR strings & Thursday P1 cell OCR string
        var bin = imgSvc.preprocessForOcr(imgSvc.decodeImage(bytes));
        var tbl = grid.detect(bin);
        System.out.println("GRID|rows=" + (tbl.rowLines().size() - 1) + "|cols=" + (tbl.colLines().size() - 1) + "|cells=" + tbl.cells().size());
        System.out.println("COL_LINES=" + tbl.colLines());
        for (var c : tbl.cells()) {
            if (c.rowIndex() == 5 && c.colIndex() <= 2) {
                var r = c.bounds();
                int pad = Math.min(4, Math.min(r.width, r.height) / 10);
                var sub = bin.getSubimage(Math.max(0, r.x + pad), Math.max(0, r.y + pad),
                        Math.max(4, Math.min(bin.getWidth() - r.x - pad, r.width - 2 * pad)),
                        Math.max(4, Math.min(bin.getHeight() - r.y - pad, r.height - 2 * pad)));
                System.out.printf("THU_CELL|r=%d|c=%d|cs=%d|txt=%s%n",
                        c.rowIndex(), c.colIndex(), c.colSpan(),
                        ocr.recognize(sub, 6).text().replaceAll("\\R+", " / ").trim());
            }
        }
    }
}
