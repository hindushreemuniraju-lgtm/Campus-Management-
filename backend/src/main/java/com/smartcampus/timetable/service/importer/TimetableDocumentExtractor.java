package com.smartcampus.timetable.service.importer;

import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.service.importer.OcrEngine.OcrResult;
import com.smartcampus.timetable.service.importer.TimetableTextParser.ExtractedMetadata;
import com.smartcampus.timetable.service.importer.TimetableTextParser.RawSlotCandidate;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
 * Extracts raw timetable text, metadata, and slot candidates from PDF (digital & scanned),
 * PNG/JPEG/WEBP images, XLSX workbooks, and CSV files using self-hosted processing.
 */
@Service
public class TimetableDocumentExtractor {

    public record ExtractionOutput(
            int totalPages,
            String extractionMethod,
            ExtractedMetadata metadata,
            List<RawSlotCandidate> slots,
            List<String> warnings
    ) {}

    private final ImagePreprocessingService imageService;
    private final OcrEngine ocrEngine;
    private final TimetableTextParser textParser;
    private final int maxPages;

    public TimetableDocumentExtractor(
            ImagePreprocessingService imageService,
            OcrEngine ocrEngine,
            TimetableTextParser textParser,
            @Value("${smartcampus.timetable.import-jobs.max-pages:8}") int maxPages
    ) {
        this.imageService = imageService;
        this.ocrEngine = ocrEngine;
        this.textParser = textParser;
        this.maxPages = Math.max(1, maxPages);
    }

    public ExtractionOutput extract(
            ImportSourceFormat format,
            byte[] bytes,
            String selectedPagesSpec
    ) throws IOException {
        return switch (format) {
            case PDF -> extractPdf(bytes, selectedPagesSpec);
            case PNG, JPEG, WEBP -> extractImage(bytes);
            case XLSX -> extractXlsx(bytes);
            case CSV -> extractCsv(bytes);
        };
    }

    private ExtractionOutput extractPdf(byte[] bytes, String selectedPagesSpec) throws IOException {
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

            for (int p : pagesToProcess) {
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                String pageText = stripper.getText(doc);

                if (pageText != null && pageText.trim().length() >= 40) {
                    usedText = true;
                    combinedText.append(pageText).append('\n');
                    allSlots.addAll(textParser.parsePageText(p, pageText));
                } else {
                    usedOcr = true;
                    BufferedImage rendered = renderer.renderImageWithDPI(p - 1, 200f);
                    BufferedImage preprocessed = imageService.preprocessForOcr(rendered);
                    OcrResult ocr = ocrEngine.recognize(preprocessed);
                    if (!ocr.available()) {
                        warnings.add("Page " + p + ": " + ocr.diagnosticNote());
                    } else if (ocr.text() != null && !ocr.text().isBlank()) {
                        combinedText.append(ocr.text()).append('\n');
                        allSlots.addAll(textParser.parsePageText(p, ocr.text()));
                    } else {
                        warnings.add("Page " + p + " scanned OCR produced no readable text.");
                    }
                }
            }

            String method = usedOcr && !usedText ? "PDF_OCR"
                    : (usedText && usedOcr ? "PDF_HYBRID" : "PDF_TEXT");
            ExtractedMetadata metadata = textParser.extractMetadata(combinedText.toString());
            return new ExtractionOutput(totalPages, method, metadata, allSlots, warnings);
        }
    }

    private ExtractionOutput extractImage(byte[] bytes) throws IOException {
        List<String> warnings = new ArrayList<>();
        BufferedImage raw = imageService.decodeImage(bytes);
        BufferedImage preprocessed = imageService.preprocessForOcr(raw);
        OcrResult ocr = ocrEngine.recognize(preprocessed);
        if (!ocr.available()) {
            warnings.add(ocr.diagnosticNote());
            return new ExtractionOutput(
                    1,
                    "MANUAL_FALLBACK",
                    new ExtractedMetadata(null, null, null, null, null, null),
                    List.of(),
                    warnings
            );
        }
        ExtractedMetadata metadata = textParser.extractMetadata(ocr.text());
        List<RawSlotCandidate> slots = textParser.parsePageText(1, ocr.text());
        if (slots.isEmpty()) {
            warnings.add("OCR completed but no structured timetable grid rows were recognized. You can add or map entries manually.");
        }
        return new ExtractionOutput(1, "IMAGE_OCR", metadata, slots, warnings);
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
