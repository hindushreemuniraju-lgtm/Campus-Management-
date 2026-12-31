package com.smartcampus.timetable.service.importer;

import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.service.importer.DocumentLegendParser.DocumentLegend;
import com.smartcampus.timetable.service.importer.DocumentLegendParser.LegendEntry;
import com.smartcampus.timetable.service.importer.OcrEngine.OcrResult;
import com.smartcampus.timetable.service.importer.TableGridDetector.DetectedCell;
import com.smartcampus.timetable.service.importer.TableGridDetector.DetectedTable;
import com.smartcampus.timetable.service.importer.TimetableTextParser.ExtractedMetadata;
import com.smartcampus.timetable.service.importer.TimetableTextParser.RawSlotCandidate;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Extracts raw timetable text, metadata, legends, and spatial grid slot candidates
 * from PDF (digital & scanned), PNG/JPEG/WEBP images, XLSX workbooks, and CSV files.
 */
@Service
public class TimetableDocumentExtractor {

    public record CropRegion(double x, double y, double width, double height) {}

    public interface ImportProgressCallback {
        void onProgress(int percent, String extractionMethod);
        default boolean isCancelled() {
            return Thread.currentThread().isInterrupted();
        }
        ImportProgressCallback NOOP = (percent, method) -> {};
    }

    public record ExtractionOutput(
            int totalPages,
            String extractionMethod,
            ExtractedMetadata metadata,
            List<RawSlotCandidate> slots,
            List<String> warnings
    ) {}

    private static final Pattern ROOM_HEADER_PATTERN = Pattern.compile(
            "(?i)(?:lecture\\s*hall|room|hall)\\s*[:\\-]?\\s*([A-Z0-9-]{2,20})"
    );

    private final ImagePreprocessingService imageService;
    private final OcrEngine ocrEngine;
    private final TimetableTextParser textParser;
    private final TableGridDetector gridDetector;
    private final DocumentLegendParser legendParser;
    private final int maxPages;

    public TimetableDocumentExtractor(
            ImagePreprocessingService imageService,
            OcrEngine ocrEngine,
            TimetableTextParser textParser,
            TableGridDetector gridDetector,
            DocumentLegendParser legendParser,
            @Value("${smartcampus.timetable.import-jobs.max-pages:8}") int maxPages
    ) {
        this.imageService = imageService;
        this.ocrEngine = ocrEngine;
        this.textParser = textParser;
        this.gridDetector = gridDetector;
        this.legendParser = legendParser;
        this.maxPages = Math.max(1, maxPages);
    }

    public record HeaderPeriodSpec(
            int periodNumber,
            String label,
            PeriodType periodType,
            LocalTime startTime,
            LocalTime endTime,
            int displayOrder
    ) {}

    public record DocumentInsights(
            boolean tableDetected,
            boolean legendDetected,
            String defaultRoom,
            List<HeaderPeriodSpec> headerPeriods,
            DocumentLegend legend,
            String rawHeaderText,
            String rawLegendText
    ) {}

    /**
     * Fast inspection of the stored document's header (period timings, breaks, default room)
     * and bottom legend (official subject codes, names, joint faculty, counsellors) without
     * re-running OCR on every body cell.
     */
    public DocumentInsights extractDocumentInsights(
            ImportSourceFormat format,
            byte[] bytes,
            String selectedPagesSpec
    ) throws IOException {
        if (format == ImportSourceFormat.PDF) {
            try (PDDocument doc = Loader.loadPDF(bytes)) {
                if (doc.isEncrypted() || doc.getNumberOfPages() <= 0) {
                    return new DocumentInsights(false, false, null, List.of(),
                            new DocumentLegend(List.of(), Map.of(), Map.of(), List.of()), "", "");
                }
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setSortByPosition(true);
                stripper.setStartPage(1);
                stripper.setEndPage(Math.min(doc.getNumberOfPages(), 2));
                String text = stripper.getText(doc);
                if (text != null && text.trim().length() >= 40) {
                    DocumentLegend legend = legendParser.parse(text);
                    return new DocumentInsights(false, !legend.entries().isEmpty(),
                            extractDefaultRoom(text), List.of(), legend, text, text);
                }
                if (!ocrEngine.isAvailable()) {
                    return new DocumentInsights(false, false, null, List.of(),
                            new DocumentLegend(List.of(), Map.of(), Map.of(), List.of()), "", "");
                }
                BufferedImage rendered = new PDFRenderer(doc).renderImageWithDPI(0, 220f);
                return extractRasterInsights(rendered);
            }
        }
        if (format == ImportSourceFormat.PNG || format == ImportSourceFormat.JPEG || format == ImportSourceFormat.WEBP) {
            if (!ocrEngine.isAvailable()) {
                return new DocumentInsights(false, false, null, List.of(),
                        new DocumentLegend(List.of(), Map.of(), Map.of(), List.of()), "", "");
            }
            BufferedImage raw = imageService.decodeImage(bytes);
            return extractRasterInsights(raw);
        }
        return new DocumentInsights(false, false, null, List.of(),
                new DocumentLegend(List.of(), Map.of(), Map.of(), List.of()), "", "");
    }

    private DocumentInsights extractRasterInsights(BufferedImage raw) throws IOException {
        BufferedImage binary = imageService.preprocessForOcr(raw);
        DetectedTable table = gridDetector.detect(binary);
        if (table == null || table.cells().size() < 6) {
            String full = ocrEngine.recognize(binary, 6).text();
            DocumentLegend legend = legendParser.parse(full);
            return new DocumentInsights(false, !legend.entries().isEmpty(),
                    extractDefaultRoom(full), List.of(), legend, full, full);
        }

        Rectangle tb = table.tableBounds();
        StringBuilder headerBuilder = new StringBuilder();
        if (tb.y > 40) {
            BufferedImage headerCrop = binary.getSubimage(0, 0, binary.getWidth(), tb.y);
            headerBuilder.append(ocrEngine.recognize(headerCrop, 6).text()).append('\n');
        }

        Map<Integer, List<DetectedCell>> byRow = new HashMap<>();
        for (DetectedCell cell : table.cells()) {
            byRow.computeIfAbsent(cell.rowIndex(), k -> new ArrayList<>()).add(cell);
        }
        int numRows = table.rowLines().size() - 1;
        int numCols = table.colLines().size() - 1;

        int timeHeaderRow = 0;
        Map<Integer, LocalTime[]> colTimes = new HashMap<>();
        Map<Integer, String> colBreakLabels = new HashMap<>();
        for (int candidateRow = 0; candidateRow <= Math.min(2, numRows - 1); candidateRow++) {
            List<DetectedCell> candidateCells = byRow.getOrDefault(candidateRow, List.of());
            if (candidateCells.size() < 3) continue;
            Map<Integer, LocalTime[]> cTimes = new HashMap<>();
            Map<Integer, String> cBreaks = new HashMap<>();
            boolean firstHeader = false;
            for (DetectedCell hc : candidateCells) {
                String txt = ocrCell(binary, hc.bounds());
                if (hc.colIndex() == 0) {
                    String up = txt.toUpperCase(Locale.ROOT);
                    if (up.contains("TIME") || up.contains("DAY") || up.contains("PERIOD")) {
                        firstHeader = true;
                    }
                    continue;
                }
                LocalTime[] times = TimetableTextParser.parseTimeRange(txt);
                if (times != null) {
                    cTimes.put(hc.colIndex(), times);
                }
                if (isBreakLabel(txt)) {
                    cBreaks.put(hc.colIndex(), normalizeBreakLabel(txt));
                }
            }
            if (cTimes.size() >= 2 || (firstHeader && candidateCells.size() >= 4)) {
                timeHeaderRow = candidateRow;
                colTimes = cTimes;
                colBreakLabels = cBreaks;
                break;
            }
        }

        // Also detect vertical merged break columns (e.g., LUNCH BREAK / TEA BREAK)
        for (DetectedCell cell : table.cells()) {
            if (cell.rowIndex() > timeHeaderRow && cell.rowSpan() >= 3) {
                String txt = ocrCell(binary, cell.bounds());
                if (isBreakLabel(txt)) {
                    String lbl = normalizeBreakLabel(txt);
                    for (int cc = cell.colIndex(); cc < cell.colIndex() + cell.colSpan(); cc++) {
                        colBreakLabels.putIfAbsent(cc, lbl);
                    }
                }
            }
        }
        // Check single-row cells in the first day row for TEA BREAK if colSpan==1 and rowSpan<3
        for (DetectedCell cell : byRow.getOrDefault(timeHeaderRow + 1, List.of())) {
            if (cell.colIndex() > 0 && !colBreakLabels.containsKey(cell.colIndex())) {
                String txt = ocrCell(binary, cell.bounds());
                if (isBreakLabel(txt)) {
                    colBreakLabels.put(cell.colIndex(), normalizeBreakLabel(txt));
                }
            }
        }

        // Fill any missing/OCR-blurred header period timings cleanly from adjacent columns
        // (e.g. if Tea Break 10:50-11:10 was blurred between P2 end 10:50 and P3 start 11:10)
        for (int c = 1; c < numCols; c++) {
            if (colTimes.containsKey(c)) continue;
            LocalTime[] prev = c > 1 ? colTimes.get(c - 1) : null;
            LocalTime[] next = c + 1 < numCols ? colTimes.get(c + 1) : null;
            if (prev != null && next != null && next[0].isAfter(prev[1])) {
                colTimes.put(c, new LocalTime[]{prev[1], next[0]});
            }
        }

        List<HeaderPeriodSpec> headerPeriods = new ArrayList<>();
        int teachingNum = 1;
        int breakNum = 101;
        int displayOrder = 1;
        for (int c = 1; c < numCols; c++) {
            LocalTime[] times = colTimes.get(c);
            if (times == null) continue;
            if (colBreakLabels.containsKey(c)) {
                headerPeriods.add(new HeaderPeriodSpec(
                        breakNum++, colBreakLabels.get(c), PeriodType.BREAK,
                        times[0], times[1], displayOrder++));
            } else {
                headerPeriods.add(new HeaderPeriodSpec(
                        teachingNum, "Period " + teachingNum, PeriodType.TEACHING,
                        times[0], times[1], displayOrder++));
                teachingNum++;
            }
        }

        String headerText = headerBuilder.toString();
        String defaultRoom = extractDefaultRoom(headerText);

        String legendText = "";
        int belowY = tb.y + tb.height + 4;
        int remainingH = binary.getHeight() - belowY;
        if (remainingH > 50) {
            int legendH = (int) Math.round(remainingH * 0.80);
            BufferedImage legendCrop = binary.getSubimage(0, belowY, binary.getWidth(), legendH);
            legendText = ocrEngine.recognize(legendCrop, 6).text();
        }
        DocumentLegend legend = legendParser.parse(legendText);
        return new DocumentInsights(
                true, !legend.entries().isEmpty(), defaultRoom, headerPeriods, legend, headerText, legendText);
    }

    private String normalizeBreakLabel(String txt) {
        String norm = txt.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        if (norm.contains("LUNCH")) return "Lunch Break";
        if (norm.contains("TEA")) return "Tea Break";
        if (norm.contains("SHORT")) return "Short Break";
        return "Break";
    }

    public ExtractionOutput extract(
            ImportSourceFormat format,
            byte[] bytes,
            String selectedPagesSpec
    ) throws IOException {
        return extract(format, bytes, selectedPagesSpec, 0, null);
    }

    public ExtractionOutput extract(
            ImportSourceFormat format,
            byte[] bytes,
            String selectedPagesSpec,
            int rotationDegrees,
            CropRegion crop
    ) throws IOException {
        return extract(format, bytes, selectedPagesSpec, rotationDegrees, crop, ImportProgressCallback.NOOP);
    }

    public ExtractionOutput extract(
            ImportSourceFormat format,
            byte[] bytes,
            String selectedPagesSpec,
            int rotationDegrees,
            CropRegion crop,
            ImportProgressCallback progress
    ) throws IOException {
        ImportProgressCallback cb = progress != null ? progress : ImportProgressCallback.NOOP;
        return switch (format) {
            case PDF -> extractPdf(bytes, selectedPagesSpec, rotationDegrees, crop, cb);
            case PNG, JPEG, WEBP -> extractImage(bytes, rotationDegrees, crop, cb);
            case XLSX -> extractXlsx(bytes);
            case CSV -> extractCsv(bytes);
        };
    }

    private ExtractionOutput extractPdf(
            byte[] bytes,
            String selectedPagesSpec,
            int rotationDegrees,
            CropRegion crop,
            ImportProgressCallback progress
    ) throws IOException {
        List<String> warnings = new ArrayList<>();
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            if (doc.isEncrypted()) {
                throw new IOException("Encrypted or password-protected PDF files are not supported.");
            }
            int totalPages = doc.getNumberOfPages();
            if (totalPages <= 0) {
                throw new IOException("PDF document contains zero pages.");
            }
            if (totalPages > maxPages) {
                warnings.add("PDF has " + totalPages + " pages; processing capped at first " + maxPages + " pages.");
            }

            Set<Integer> pagesToProcess = resolveSelectedPages(selectedPagesSpec, Math.min(totalPages, maxPages));
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            PDFRenderer renderer = new PDFRenderer(doc);

            StringBuilder combinedText = new StringBuilder();
            List<RawSlotCandidate> allSlots = new ArrayList<>();
            boolean usedOcr = false;
            boolean usedText = false;
            ExtractedMetadata detectedMeta = null;

            int pageIdx = 0;
            int totalToProcess = Math.max(1, pagesToProcess.size());
            for (int p : pagesToProcess) {
                if (progress.isCancelled()) {
                    throw new IOException("Timetable import job was cancelled.");
                }
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                String pageText = stripper.getText(doc);

                if (pageText != null && pageText.trim().length() >= 40) {
                    usedText = true;
                    combinedText.append(pageText).append('\n');
                    allSlots.addAll(textParser.parsePageText(p, pageText));
                    int pct = 25 + (int) Math.round(((pageIdx + 1) * 60.0) / totalToProcess);
                    progress.onProgress(Math.min(85, pct), usedOcr ? "PDF_HYBRID" : "PDF_TEXT");
                } else {
                    usedOcr = true;
                    progress.onProgress(25 + (int) Math.round((pageIdx * 60.0) / totalToProcess), usedText ? "PDF_HYBRID" : "PDF_OCR");
                    BufferedImage rendered = renderer.renderImageWithDPI(p - 1, 220f);
                    ExtractionOutput pageOut = processRasterPage(p, rendered, rotationDegrees, crop, progress);
                    warnings.addAll(pageOut.warnings());
                    if (detectedMeta == null && pageOut.metadata() != null) {
                        detectedMeta = pageOut.metadata();
                    }
                    allSlots.addAll(pageOut.slots());
                }
                pageIdx++;
            }

            String method = usedOcr && !usedText ? "PDF_OCR"
                    : (usedText && usedOcr ? "PDF_HYBRID" : "PDF_TEXT");
            ExtractedMetadata metadata = usedText ? textParser.extractMetadata(combinedText.toString()) : detectedMeta;
            if (metadata == null) {
                metadata = new ExtractedMetadata(null, null, null, null, null, null);
            }
            return new ExtractionOutput(totalPages, method, metadata, allSlots, warnings);
        }
    }

    private ExtractionOutput extractImage(
            byte[] bytes,
            int rotationDegrees,
            CropRegion crop,
            ImportProgressCallback progress
    ) throws IOException {
        BufferedImage raw = imageService.decodeImage(bytes);
        return processRasterPage(1, raw, rotationDegrees, crop, progress);
    }

    private ExtractionOutput processRasterPage(
            int pageNumber,
            BufferedImage raw,
            int rotationDegrees,
            CropRegion crop,
            ImportProgressCallback progress
    ) throws IOException {
        List<String> warnings = new ArrayList<>();
        BufferedImage working = raw;
        if (crop != null && crop.width() > 0.05 && crop.height() > 0.05) {
            working = imageService.cropNormalized(working, crop.x(), crop.y(), crop.width(), crop.height());
        }
        if (rotationDegrees != 0) {
            working = imageService.rotate(working, rotationDegrees);
        }

        progress.onProgress(22, ocrEngine.isAvailable() ? "IMAGE_OCR" : "MANUAL_FALLBACK");
        BufferedImage preprocessed = imageService.preprocessForOcr(working);
        if (!ocrEngine.isAvailable()) {
            OcrResult probe = ocrEngine.recognize(preprocessed);
            warnings.add(probe.diagnosticNote());
            return new ExtractionOutput(
                    1,
                    "MANUAL_FALLBACK",
                    new ExtractedMetadata(null, null, null, null, null, null),
                    List.of(),
                    warnings
            );
        }

        if (progress.isCancelled()) {
            throw new IOException("Timetable import job was cancelled.");
        }
        progress.onProgress(32, "IMAGE_OCR");

        // Spatial Table Grid Detection & Cell-by-Cell OCR
        DetectedTable table = gridDetector.detect(preprocessed);
        if (table != null && table.cells().size() >= 6) {
            return extractFromDetectedTable(pageNumber, preprocessed, table, warnings, progress);
        }

        // Fallback for borderless screenshots: whole-page OCR
        OcrResult ocr = ocrEngine.recognize(preprocessed, 6);
        progress.onProgress(80, "IMAGE_OCR");
        ExtractedMetadata metadata = textParser.extractMetadata(ocr.text());
        List<RawSlotCandidate> slots = textParser.parsePageText(pageNumber, ocr.text());
        if (slots.isEmpty()) {
            warnings.add("OCR completed on borderless image but no structured timetable rows were recognized. Try cropping tightly around the timetable grid or rotating if tilted.");
        }
        return new ExtractionOutput(1, "IMAGE_OCR", metadata, slots, warnings);
    }

    private ExtractionOutput extractFromDetectedTable(
            int pageNumber,
            BufferedImage binary,
            DetectedTable table,
            List<String> warnings,
            ImportProgressCallback progress
    ) throws IOException {
        Rectangle tb = table.tableBounds();

        // 1. OCR header above table
        StringBuilder headerBuilder = new StringBuilder();
        if (tb.y > 40) {
            BufferedImage headerCrop = binary.getSubimage(0, 0, binary.getWidth(), tb.y);
            headerBuilder.append(ocrEngine.recognize(headerCrop, 6).text()).append('\n');
        }

        // Group cells by row first so we can detect if row 0 is a full-width college banner
        Map<Integer, List<DetectedCell>> byRow = new HashMap<>();
        for (DetectedCell cell : table.cells()) {
            byRow.computeIfAbsent(cell.rowIndex(), k -> new ArrayList<>()).add(cell);
        }

        int numRows = table.rowLines().size() - 1;
        int numCols = table.colLines().size() - 1;

        // Detect which row (0..2) is the actual time-slot header row
        int timeHeaderRow = 0;
        Map<Integer, LocalTime[]> colTimes = new HashMap<>();
        Map<Integer, Boolean> breakColumns = new HashMap<>();
        for (int candidateRow = 0; candidateRow <= Math.min(2, numRows - 1); candidateRow++) {
            List<DetectedCell> candidateCells = byRow.getOrDefault(candidateRow, List.of());
            if (candidateCells.size() < 3) {
                continue;
            }
            Map<Integer, LocalTime[]> candidateTimes = new HashMap<>();
            Map<Integer, Boolean> candidateBreaks = new HashMap<>();
            boolean firstColLooksLikeTimeDay = false;
            for (DetectedCell hc : candidateCells) {
                String cellTxt = ocrCell(binary, hc.bounds());
                if (hc.colIndex() == 0) {
                    String up = cellTxt.toUpperCase(Locale.ROOT);
                    if (up.contains("TIME") || up.contains("DAY") || up.contains("PERIOD")) {
                        firstColLooksLikeTimeDay = true;
                    }
                    continue;
                }
                LocalTime[] times = TimetableTextParser.parseTimeRange(cellTxt);
                if (times != null) {
                    candidateTimes.put(hc.colIndex(), times);
                }
                if (isBreakLabel(cellTxt)) {
                    candidateBreaks.put(hc.colIndex(), true);
                }
            }
            if (candidateTimes.size() >= 2 || (firstColLooksLikeTimeDay && candidateCells.size() >= 4)) {
                timeHeaderRow = candidateRow;
                colTimes = candidateTimes;
                breakColumns = candidateBreaks;
                break;
            }
        }
        // Gap-fill any OCR-blurred header time column strictly between adjacent valid columns
        for (int c = 1; c < numCols; c++) {
            if (colTimes.containsKey(c)) continue;
            LocalTime[] prev = c > 1 ? colTimes.get(c - 1) : null;
            LocalTime[] next = c + 1 < numCols ? colTimes.get(c + 1) : null;
            if (prev != null && next != null && next[0].isAfter(prev[1])) {
                colTimes.put(c, new LocalTime[]{prev[1], next[0]});
            }
        }

        // Include any full-width banner rows above timeHeaderRow in headerText
        for (int br = 0; br < timeHeaderRow; br++) {
            for (DetectedCell bc : byRow.getOrDefault(br, List.of())) {
                headerBuilder.append(ocrCell(binary, bc.bounds())).append('\n');
            }
        }
        String headerText = headerBuilder.toString();
        ExtractedMetadata metadata = textParser.extractMetadata(headerText);
        String defaultRoom = extractDefaultRoom(headerText);

        progress.onProgress(40, "IMAGE_OCR");
        if (progress.isCancelled()) {
            throw new IOException("Timetable import job was cancelled.");
        }

        // 2. OCR legend below table (excluding bottom signature area)
        String legendText = "";
        int belowY = tb.y + tb.height + 4;
        int remainingH = binary.getHeight() - belowY;
        if (remainingH > 50) {
            int legendH = (int) Math.round(remainingH * 0.78);
            BufferedImage legendCrop = binary.getSubimage(0, belowY, binary.getWidth(), legendH);
            legendText = ocrEngine.recognize(legendCrop, 6).text();
        }
        DocumentLegend legend = legendParser.parse(legendText);

        // 3. Build non-break teaching period numbering (1..N)
        Map<Integer, Integer> colToTeachingPeriod = new HashMap<>();
        // First pass: detect columns whose cells across rows are vertical LUNCH/TEA BREAK
        for (DetectedCell cell : table.cells()) {
            if (cell.rowIndex() > timeHeaderRow && cell.rowSpan() >= 3) {
                String txt = ocrCell(binary, cell.bounds());
                if (isBreakLabel(txt)) {
                    for (int cc = cell.colIndex(); cc < cell.colIndex() + cell.colSpan(); cc++) {
                        breakColumns.put(cc, true);
                    }
                }
            }
        }
        // Second pass: also mark columns where the first day row shows a break cell (e.g. TEA BREAK rowSpan=1..2)
        for (DetectedCell cell : byRow.getOrDefault(timeHeaderRow + 1, List.of())) {
            if (cell.colIndex() > 0 && !Boolean.TRUE.equals(breakColumns.get(cell.colIndex()))) {
                String txt = ocrCell(binary, cell.bounds());
                if (isBreakLabel(txt)) {
                    breakColumns.put(cell.colIndex(), true);
                }
            }
        }
        int pNum = 1;
        for (int c = 1; c < numCols; c++) {
            if (!Boolean.TRUE.equals(breakColumns.get(c))) {
                colToTeachingPeriod.put(c, pNum++);
            }
        }

        List<RawSlotCandidate> slots = new ArrayList<>();
        int totalDayRows = Math.max(1, numRows - (timeHeaderRow + 1));
        for (int r = timeHeaderRow + 1; r < numRows; r++) {
            if (progress.isCancelled()) {
                throw new IOException("Timetable import job was cancelled.");
            }
            int rowProgress = 45 + (int) Math.round(((r - timeHeaderRow) * 40.0) / totalDayRows);
            progress.onProgress(Math.min(85, rowProgress), "IMAGE_OCR");

            List<DetectedCell> rowCells = new ArrayList<>(byRow.getOrDefault(r, List.of()));
            rowCells.sort((a, b) -> Integer.compare(a.colIndex(), b.colIndex()));
            if (rowCells.isEmpty()) continue;

            DayOfWeek rowDay = null;
            String rawDayText = null;
            for (DetectedCell cell : rowCells) {
                if (cell.colIndex() == 0) {
                    rawDayText = ocrCell(binary, cell.bounds());
                    rowDay = TimetableTextParser.parseDay(rawDayText);
                    break;
                }
            }
            // Recover day label if col 0 was merged with the row above (e.g. FRIDAY/SATURDAY)
            if (rowDay == null && numCols > 1) {
                int x1 = table.colLines().get(0);
                int x2 = table.colLines().get(1);
                int y1 = table.rowLines().get(r);
                int y2 = table.rowLines().get(r + 1);
                if (x2 > x1 + 10 && y2 > y1 + 10) {
                    rawDayText = ocrCell(binary, new Rectangle(x1, y1, x2 - x1, y2 - y1));
                    rowDay = TimetableTextParser.parseDay(rawDayText);
                }
            }
            if (rowDay == null) continue;

            List<DetectedCell> dataCells = rowCells.stream().filter(c -> c.colIndex() > 0).toList();
            for (int i = 0; i < dataCells.size(); i++) {
                DetectedCell cell = dataCells.get(i);
                String cellText = ocrCell(binary, cell.bounds()).replaceAll("\\R+", " ").trim();
                if (cellText.isBlank() || cellText.equals("-")) continue;

                boolean isBreak = Boolean.TRUE.equals(breakColumns.get(cell.colIndex())) || isBreakLabel(cellText);
                int combinedColSpan = cell.colSpan();

                // Merge adjacent split single-period cells (e.g. "or" + "PJ" -> "OOPJ") if combined matches legend
                if (!isBreak && i + 1 < dataCells.size()) {
                    DetectedCell next = dataCells.get(i + 1);
                    if (next.colIndex() == cell.colIndex() + cell.colSpan()
                            && !Boolean.TRUE.equals(breakColumns.get(next.colIndex()))
                            && legendParser.resolveCellText(cellText, legend) == null) {
                        String nextText = ocrCell(binary, next.bounds()).replaceAll("\\R+", " ").trim();
                        if (!nextText.isBlank() && !isBreakLabel(nextText)
                                && legendParser.resolveCellText(nextText, legend) == null) {
                            String merged = (cellText + nextText).replaceAll("\\s+", "");
                            String mergedSpaced = cellText + " " + nextText;
                            if (legendParser.resolveCellText(merged, legend) != null
                                    || legendParser.resolveCellText(mergedSpaced, legend) != null
                                    || isOopjSplit(cellText, nextText)
                                    || isCommunityProjectSplit(cellText, nextText)) {
                                cellText = isOopjSplit(cellText, nextText) ? "OOPJ" : mergedSpaced;
                                combinedColSpan = cell.colSpan() + next.colSpan();
                                i++;
                            }
                        }
                    }
                }

                // If a single cell still spans 2 periods and contains two distinct legend abbreviations (e.g. "os DD&CO"),
                // split cleanly across those two periods rather than merging them into a fake 2-period lab.
                if (!isBreak && combinedColSpan == 2 && !cellText.contains("(")
                        && !cellText.toUpperCase(Locale.ROOT).contains("LAB")
                        && !cellText.toUpperCase(Locale.ROOT).contains("ACT")
                        && !cellText.toUpperCase(Locale.ROOT).contains("PROJ")
                        && legendParser.resolveCellText(cellText, legend) == null) {
                    List<String> parts = java.util.Arrays.stream(
                                    cellText.replaceAll("[←→<>€£|]+", " ").trim().split("\\s+"))
                            .map(t -> t.replaceAll("^[^A-Za-z0-9]+|[^A-Za-z0-9]+$", ""))
                            .filter(t -> !t.isBlank() && t.matches(".*[A-Za-z].*"))
                            .toList();
                    if (parts.size() == 2
                            && legendParser.resolveCellText(parts.get(0), legend) != null
                            && legendParser.resolveCellText(parts.get(1), legend) != null) {
                        for (int k = 0; k < 2; k++) {
                            int colIdx = cell.colIndex() + k;
                            Integer pN = colToTeachingPeriod.get(colIdx);
                            LocalTime[] tK = colTimes.get(colIdx);
                            LegendEntry lm = legendParser.resolveCellText(parts.get(k), legend);
                            slots.add(new RawSlotCandidate(
                                    pageNumber, rawDayText, pN != null ? "P" + pN : null,
                                    tK != null ? tK[0] + "-" + tK[1] : null,
                                    lm.courseCode(),
                                    extractFacultyFromCellOrLegend(parts.get(k), lm, legend),
                                    defaultRoom,
                                    TimetableTextParser.inferClassTypeName(parts.get(k), 1),
                                    null, rowDay, pN, tK != null ? tK[0] : null, tK != null ? tK[1] : null,
                                    false, 1
                            ));
                        }
                        continue;
                    }
                }

                Integer periodNum = colToTeachingPeriod.get(cell.colIndex());
                LocalTime[] startTimes = colTimes.get(cell.colIndex());
                LocalTime startTime = startTimes != null ? startTimes[0] : null;
                LocalTime endTime = startTimes != null ? startTimes[1] : null;

                // Calculate teaching period span across combinedColSpan (excluding break columns)
                int teachingSpan = 0;
                for (int cc = cell.colIndex(); cc < cell.colIndex() + combinedColSpan; cc++) {
                    if (!Boolean.TRUE.equals(breakColumns.get(cc))) {
                        teachingSpan++;
                        if (periodNum == null) {
                            periodNum = colToTeachingPeriod.get(cc);
                        }
                        if (startTime == null && colTimes.get(cc) != null) {
                            startTime = colTimes.get(cc)[0];
                        }
                        if (colTimes.get(cc) != null) {
                            endTime = colTimes.get(cc)[1];
                        }
                    }
                }
                int span = Math.max(1, teachingSpan);

                if (isBreak) {
                    slots.add(new RawSlotCandidate(
                            pageNumber, rawDayText, periodNum != null ? "P" + periodNum : "BREAK",
                            startTime != null && endTime != null ? startTime + "-" + endTime : null,
                            cellText, null, null, "BREAK", null,
                            rowDay, periodNum, startTime, endTime, true, 1
                    ));
                    continue;
                }

                LegendEntry legendMatch = legendParser.resolveCellText(cellText, legend);
                String subjText = legendMatch != null ? legendMatch.courseCode() : cleanCellSubject(cellText);
                if (TimetableTextParser.looksLikeTimeRange(subjText)) {
                    subjText = "";
                }
                String facText = extractFacultyFromCellOrLegend(cellText, legendMatch, legend);
                String ctype = TimetableTextParser.inferClassTypeName(cellText, span);

                slots.add(new RawSlotCandidate(
                        pageNumber,
                        rawDayText,
                        periodNum != null ? "P" + periodNum : null,
                        startTime != null && endTime != null ? startTime + "-" + endTime : null,
                        subjText,
                        facText,
                        defaultRoom,
                        ctype,
                        null,
                        rowDay,
                        periodNum,
                        startTime,
                        endTime,
                        false,
                        span
                ));
            }
        }

        if (slots.isEmpty()) {
            warnings.add("Table grid detected (" + table.cells().size() + " cells) but no weekday rows were recognized. Try rotating or cropping tightly around the table.");
        }
        return new ExtractionOutput(1, "IMAGE_OCR", metadata, slots, warnings);
    }

    private boolean isOopjSplit(String left, String right) {
        String l = left.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        String r = right.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        return (l.equals("OR") || l.equals("OO") || l.equals("OP") || l.equals("00")) && r.contains("PJ");
    }

    private boolean isCommunityProjectSplit(String left, String right) {
        String l = left.replaceAll("[^A-Za-z]", "").toUpperCase(Locale.ROOT);
        return l.contains("COMMENIT") || l.contains("COMMUNIT");
    }

    private String ocrCell(BufferedImage binary, Rectangle r) {
        int pad = Math.min(5, Math.min(r.width, r.height) / 10);
        int x = Math.max(0, r.x + pad);
        int y = Math.max(0, r.y + pad);
        int w = Math.max(4, Math.min(binary.getWidth() - x, r.width - 2 * pad));
        int h = Math.max(4, Math.min(binary.getHeight() - y, r.height - 2 * pad));
        BufferedImage cellImg = binary.getSubimage(x, y, w, h);
        return ocrEngine.recognize(cellImg, 6).text().trim();
    }

    private String extractDefaultRoom(String headerText) {
        if (headerText == null) return null;
        Matcher m = ROOM_HEADER_PATTERN.matcher(headerText);
        return m.find() ? m.group(1).trim() : null;
    }

    private String cleanCellSubject(String cellText) {
        String cleaned = cellText.replaceAll("[←→<>€£]+", " ")
                .replaceAll("\\(.*?\\)", "")
                .trim();
        cleaned = TimetableTextParser.stripTimeRange(cleaned);
        return TimetableTextParser.looksLikeTimeRange(cleaned) ? "" : cleaned;
    }

    private String extractFacultyFromCellOrLegend(
            String cellText,
            LegendEntry legendMatch,
            DocumentLegend legend
    ) {
        Matcher pm = Pattern.compile("\\(([^()]{2,40})\\)").matcher(cellText);
        if (pm.find()) {
            String rawParens = pm.group(1).trim();
            List<String> resolved = new ArrayList<>();
            for (String token : rawParens.split("\\+")) {
                String clean = token.trim();
                if (clean.isBlank()) continue;
                String key = clean.toUpperCase(Locale.ROOT);
                if (legend != null && legend.staffByInitials().containsKey(key)) {
                    resolved.add(legend.staffByInitials().get(key));
                } else {
                    resolved.add(clean);
                }
            }
            if (!resolved.isEmpty()) {
                return String.join(" + ", resolved);
            }
        }
        if (legendMatch != null && legendMatch.staffNames() != null) {
            List<String> split = TimetableTextParser.splitFacultyTokens(legendMatch.staffNames());
            return split.isEmpty() ? null : String.join(" + ", split);
        }
        return null;
    }

    private boolean isBreakLabel(String txt) {
        if (txt == null) return false;
        String norm = txt.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        return norm.contains("TEABREAK") || norm.contains("LUNCH") || norm.contains("SHORTBREAK")
                || norm.contains("BREAK") || norm.equals("LUNCHBREAK");
    }

    private ExtractionOutput extractXlsx(byte[] bytes) throws IOException {
        List<String> warnings = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        DataFormatter formatter = new DataFormatter();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            int sheets = Math.min(wb.getNumberOfSheets(), maxPages);
            for (int s = 0; s < sheets; s++) {
                Sheet sheet = wb.getSheetAt(s);
                for (Row row : sheet) {
                    List<String> cells = new ArrayList<>();
                    int lastCell = Math.min(row.getLastCellNum(), (short) 24);
                    for (int c = 0; c < lastCell; c++) {
                        String val = formatter.formatCellValue(row.getCell(c));
                        cells.add(SecureTimetableFileService.sanitizeCsvFormula(val));
                    }
                    if (!cells.isEmpty()) {
                        sb.append(String.join(" | ", cells)).append('\n');
                    }
                }
            }
            String text = sb.toString();
            return new ExtractionOutput(
                    Math.max(1, wb.getNumberOfSheets()),
                    "SPREADSHEET",
                    textParser.extractMetadata(text),
                    textParser.parsePageText(1, text),
                    warnings
            );
        }
    }

    private ExtractionOutput extractCsv(byte[] bytes) throws IOException {
        List<String> warnings = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        try (CSVParser parser = CSVFormat.DEFAULT.parse(
                new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8))) {
            int rows = 0;
            for (CSVRecord rec : parser) {
                if (++rows > 500) {
                    warnings.add("CSV truncated at 500 rows.");
                    break;
                }
                List<String> cells = new ArrayList<>();
                for (String val : rec) {
                    cells.add(SecureTimetableFileService.sanitizeCsvFormula(val));
                }
                sb.append(String.join(" | ", cells)).append('\n');
            }
        }
        String text = sb.toString();
        return new ExtractionOutput(
                1,
                "SPREADSHEET",
                textParser.extractMetadata(text),
                textParser.parsePageText(1, text),
                warnings
        );
    }

    private Set<Integer> resolveSelectedPages(String spec, int cappedMax) {
        Set<Integer> pages = new HashSet<>();
        if (spec == null || spec.isBlank()) {
            for (int i = 1; i <= cappedMax; i++) pages.add(i);
            return pages;
        }
        for (String part : spec.split(",")) {
            String p = part.trim();
            if (p.contains("-")) {
                String[] bounds = p.split("-");
                if (bounds.length == 2) {
                    try {
                        int a = Math.max(1, Integer.parseInt(bounds[0].trim()));
                        int b = Math.min(cappedMax, Integer.parseInt(bounds[1].trim()));
                        for (int i = a; i <= b; i++) pages.add(i);
                    } catch (NumberFormatException ignored) {
                        // ignore malformed range
                    }
                }
            } else {
                try {
                    int n = Integer.parseInt(p);
                    if (n >= 1 && n <= cappedMax) pages.add(n);
                } catch (NumberFormatException ignored) {
                    // ignore malformed number
                }
            }
        }
        if (pages.isEmpty()) {
            for (int i = 1; i <= cappedMax; i++) pages.add(i);
        }
        return pages;
    }
}
