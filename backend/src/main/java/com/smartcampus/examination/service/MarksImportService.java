package com.smartcampus.examination.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.examination.domain.AssessmentStatus;
import com.smartcampus.examination.domain.MarkResultStatus;
import com.smartcampus.examination.domain.MarksUploadBatchStatus;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentDetailDto;
import com.smartcampus.examination.dto.ExaminationDtos.MarksImportRowPreviewDto;
import com.smartcampus.examination.dto.ExaminationDtos.MarksUploadPreviewDto;
import com.smartcampus.examination.persistence.entity.AssessmentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentMarkEntity;
import com.smartcampus.examination.persistence.entity.MarksUploadBatchEntity;
import com.smartcampus.examination.persistence.repository.AssessmentJpaRepository;
import com.smartcampus.examination.persistence.repository.AssessmentMarkJpaRepository;
import com.smartcampus.examination.persistence.repository.MarksUploadBatchJpaRepository;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.service.TimetableImportService;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MarksImportService {

    private final AssessmentJpaRepository assessmentRepository;
    private final AssessmentMarkJpaRepository markRepository;
    private final MarksUploadBatchJpaRepository batchRepository;
    private final TeacherJpaRepository teacherRepository;
    private final AssessmentManagementService assessmentService;
    private final TimetableImportService timetableImportService;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final long maxFileBytes;
    private final int maxRows;
    private final long previewTtlMinutes;

    public MarksImportService(
            AssessmentJpaRepository assessmentRepository,
            AssessmentMarkJpaRepository markRepository,
            MarksUploadBatchJpaRepository batchRepository,
            TeacherJpaRepository teacherRepository,
            AssessmentManagementService assessmentService,
            TimetableImportService timetableImportService,
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${smartcampus.marks.upload.max-file-bytes:5242880}") long maxFileBytes,
            @Value("${smartcampus.marks.upload.max-rows:1000}") int maxRows,
            @Value("${smartcampus.marks.upload.preview-ttl-minutes:30}") long previewTtlMinutes
    ) {
        this.assessmentRepository = assessmentRepository;
        this.markRepository = markRepository;
        this.batchRepository = batchRepository;
        this.teacherRepository = teacherRepository;
        this.assessmentService = assessmentService;
        this.timetableImportService = timetableImportService;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.maxFileBytes = maxFileBytes;
        this.maxRows = maxRows;
        this.previewTtlMinutes = previewTtlMinutes;
    }

    @Transactional(readOnly = true)
    public byte[] generateCsvTemplate(UUID assessmentId, UUID teacherId) throws IOException {
        AssessmentEntity assessment = loadAuthorizedDraft(assessmentId, teacherId);
        List<AssessmentMarkEntity> roster = markRepository.findByAssessmentIdOrderByStudentUsnAsc(assessment.getId());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVPrinter printer = new CSVPrinter(
                new OutputStreamWriter(out, StandardCharsets.UTF_8),
                CSVFormat.DEFAULT.builder().setHeader("usn", "student_name", "marks_obtained", "result_status", "remarks").build())) {
            for (AssessmentMarkEntity row : roster) {
                printer.printRecord(
                        timetableImportService.sanitizeCsvCell(row.getStudent().getUsn().value()),
                        timetableImportService.sanitizeCsvCell(row.getStudent().getFirstName() + " " + row.getStudent().getLastName()),
                        row.getRawMarks() != null ? row.getRawMarks().toPlainString() : "",
                        row.getResultStatus() == MarkResultStatus.UNMARKED ? "SCORED" : row.getResultStatus().name(),
                        row.getRemarks() != null ? timetableImportService.sanitizeCsvCell(row.getRemarks()) : ""
                );
            }
        }
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateXlsxTemplate(UUID assessmentId, UUID teacherId) throws IOException {
        AssessmentEntity assessment = loadAuthorizedDraft(assessmentId, teacherId);
        List<AssessmentMarkEntity> roster = markRepository.findByAssessmentIdOrderByStudentUsnAsc(assessment.getId());
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("MarksTemplate");
            Row header = sheet.createRow(0);
            String[] cols = {"usn", "student_name", "marks_obtained", "result_status", "remarks"};
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);
            for (int i = 0; i < roster.size(); i++) {
                AssessmentMarkEntity r = roster.get(i);
                Row row = sheet.createRow(i + 1);
                row.createCell(0).setCellValue(r.getStudent().getUsn().value());
                row.createCell(1).setCellValue(r.getStudent().getFirstName() + " " + r.getStudent().getLastName());
                if (r.getRawMarks() != null) {
                    row.createCell(2).setCellValue(r.getRawMarks().doubleValue());
                } else {
                    row.createCell(2).setCellValue("");
                }
                row.createCell(3).setCellValue(r.getResultStatus() == MarkResultStatus.UNMARKED ? "SCORED" : r.getResultStatus().name());
                row.createCell(4).setCellValue(r.getRemarks() != null ? r.getRemarks() : "");
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    @Transactional
    public MarksUploadPreviewDto previewUpload(UUID assessmentId, MultipartFile file, UUID teacherId) throws IOException {
        AssessmentEntity assessment = loadAuthorizedDraft(assessmentId, teacherId);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is empty");
        }
        if (file.getSize() > maxFileBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "File exceeds maximum allowed size");
        }
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "upload.csv";
        String lower = filename.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".csv") && !lower.endsWith(".xlsx")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only .csv and .xlsx files are supported");
        }

        List<RawParsedRow> parsed = lower.endsWith(".csv")
                ? parseCsv(file.getBytes())
                : parseXlsx(file.getBytes());

        if (parsed.size() > maxRows) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Row count exceeds maximum limit of " + maxRows);
        }

        List<AssessmentMarkEntity> roster = markRepository.findByAssessmentIdOrderByStudentUsnAsc(assessmentId);
        Map<String, AssessmentMarkEntity> byUsn = new HashMap<>();
        for (AssessmentMarkEntity m : roster) {
            byUsn.put(m.getStudent().getUsn().value().toUpperCase(Locale.ROOT), m);
        }

        int allowedScale = assessment.getPolicy() != null ? assessment.getPolicy().getDecimalScale() : 2;
        Set<String> seenUsns = new HashSet<>();
        List<MarksImportRowPreviewDto> previewRows = new ArrayList<>();
        int validCount = 0;
        int invalidCount = 0;

        for (RawParsedRow raw : parsed) {
            String usn = raw.usn() != null ? raw.usn().trim().toUpperCase(Locale.ROOT) : "";
            String error = validateRawRow(raw, usn, seenUsns, byUsn, assessment.getMaxMarks(), allowedScale);
            if (!usn.isEmpty()) {
                seenUsns.add(usn);
            }

            AssessmentMarkEntity matched = byUsn.get(usn);
            String studentName = matched != null
                    ? matched.getStudent().getFirstName() + " " + matched.getStudent().getLastName()
                    : "";

            MarkResultStatus status = parseStatusSafe(raw.resultStatus());
            BigDecimal marks = parseDecimalSafe(raw.marksObtained());

            if (error == null) {
                validCount++;
                previewRows.add(new MarksImportRowPreviewDto(
                        raw.rowNumber(), usn, studentName, status, marks,
                        raw.remarks() != null ? raw.remarks().trim() : null, true, null));
            } else {
                invalidCount++;
                previewRows.add(new MarksImportRowPreviewDto(
                        raw.rowNumber(), usn, studentName, status, marks,
                        raw.remarks() != null ? raw.remarks().trim() : null, false, error));
            }
        }

        TeacherEntity teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Teacher not found"));

        Instant expiresAt = clock.instant().plus(Duration.ofMinutes(previewTtlMinutes));
        String jsonPayload = objectMapper.writeValueAsString(previewRows);
        MarksUploadBatchEntity batch = new MarksUploadBatchEntity(
                UUID.randomUUID(),
                assessment,
                teacher,
                sanitizeFilename(filename),
                previewRows.size(),
                validCount,
                invalidCount,
                jsonPayload,
                expiresAt
        );
        batchRepository.save(batch);

        return new MarksUploadPreviewDto(
                batch.getId(),
                assessmentId,
                batch.getOriginalFilename(),
                batch.getTotalRows(),
                batch.getValidRows(),
                batch.getInvalidRows(),
                batch.getBatchStatus(),
                batch.getExpiresAt(),
                previewRows
        );
    }

    @Transactional
    public AssessmentDetailDto confirmUpload(UUID assessmentId, UUID batchId, UUID teacherId) throws IOException {
        MarksUploadBatchEntity batch = batchRepository.findByIdForUpdate(batchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Upload preview batch not found"));

        if (!batch.getUploadedByTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Upload batch belongs to another lecturer");
        }
        if (!batch.getAssessment().getId().equals(assessmentId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload batch does not belong to this assessment");
        }
        if (batch.getBatchStatus() == MarksUploadBatchStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Upload batch has already been confirmed");
        }
        if (batch.getBatchStatus() == MarksUploadBatchStatus.EXPIRED || !clock.instant().isBefore(batch.getExpiresAt())) {
            batch.markExpired();
            batchRepository.save(batch);
            throw new ResponseStatusException(HttpStatus.GONE, "Upload preview has expired; upload the file again");
        }
        if (batch.getInvalidRows() > 0 || batch.getValidRows() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot confirm batch with validation errors or zero valid rows");
        }

        AssessmentEntity assessment = assessmentRepository.findByIdForUpdate(assessmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment not found"));
        if (assessment.getAssessmentStatus() != AssessmentStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assessment is no longer in DRAFT status");
        }

        List<MarksImportRowPreviewDto> rows = objectMapper.readValue(
                batch.getPreviewPayload(), new TypeReference<>() {});
        List<AssessmentMarkEntity> roster = markRepository.findByAssessmentIdOrderByStudentUsnAsc(assessmentId);
        Map<String, AssessmentMarkEntity> byUsn = new HashMap<>();
        for (AssessmentMarkEntity m : roster) {
            byUsn.put(m.getStudent().getUsn().value().toUpperCase(Locale.ROOT), m);
        }

        for (MarksImportRowPreviewDto row : rows) {
            AssessmentMarkEntity target = byUsn.get(row.usn());
            if (target == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Roster mismatch for USN " + row.usn());
            }
            target.updateDraft(row.resultStatus(), row.rawMarks(), row.remarks());
        }
        markRepository.saveAll(roster);

        batch.confirm(clock.instant());
        batchRepository.save(batch);

        AssessmentEntity reloaded = assessmentRepository.findWithContextById(assessmentId).orElse(assessment);
        return assessmentService.buildDetail(reloaded);
    }

    private AssessmentEntity loadAuthorizedDraft(UUID assessmentId, UUID teacherId) {
        AssessmentEntity assessment = assessmentRepository.findWithContextById(assessmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assessment not found"));
        if (!assessment.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assessment belongs to another lecturer");
        }
        if (assessment.getAssessmentStatus() != AssessmentStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bulk upload is permitted only while assessment is DRAFT");
        }
        return assessment;
    }

    private String validateRawRow(
            RawParsedRow raw,
            String usn,
            Set<String> seenUsns,
            Map<String, AssessmentMarkEntity> byUsn,
            BigDecimal maxMarks,
            int allowedScale
    ) {
        if (raw.hasFormula()) {
            return "Spreadsheet formulas are rejected for security";
        }
        if (isUnsafeFormulaText(raw.usn()) || isUnsafeFormulaText(raw.marksObtained())
                || isUnsafeFormulaText(raw.resultStatus()) || isUnsafeFormulaText(raw.remarks())) {
            return "Potential formula injection prefix rejected";
        }
        if (usn.isEmpty()) {
            return "USN is required";
        }
        if (seenUsns.contains(usn)) {
            return "Duplicate USN in file: " + usn;
        }
        if (!byUsn.containsKey(usn)) {
            return "USN is not in this assessment's eligible roster: " + usn;
        }

        MarkResultStatus status = parseStatusSafe(raw.resultStatus());
        if (status == null || status == MarkResultStatus.UNMARKED) {
            return "result_status must be SCORED or ABSENT";
        }

        if (status == MarkResultStatus.ABSENT) {
            if (raw.marksObtained() != null && !raw.marksObtained().trim().isEmpty()) {
                return "ABSENT student must not have numeric marks";
            }
            return null;
        }

        BigDecimal marks = parseDecimalSafe(raw.marksObtained());
        if (marks == null) {
            return "marks_obtained must be a valid number when SCORED";
        }
        if (marks.compareTo(BigDecimal.ZERO) < 0) {
            return "Marks cannot be negative";
        }
        if (marks.compareTo(maxMarks) > 0) {
            return "Marks (" + marks + ") exceed maximum (" + maxMarks + ")";
        }
        if (Math.max(0, marks.stripTrailingZeros().scale()) > allowedScale) {
            return "Decimal precision exceeds " + allowedScale + " place(s)";
        }
        return null;
    }

    private List<RawParsedRow> parseCsv(byte[] bytes) throws IOException {
        List<RawParsedRow> out = new ArrayList<>();
        try (CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .build()
                .parse(new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8))) {
            Map<String, Integer> headers = parser.getHeaderMap();
            if (headers == null || !headers.containsKey("usn") || !headers.containsKey("result_status")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV must contain 'usn' and 'result_status' headers");
            }
            int rowNum = 1;
            for (CSVRecord rec : parser) {
                rowNum++;
                String usn = rec.isMapped("usn") ? rec.get("usn") : "";
                String marks = rec.isMapped("marks_obtained") ? rec.get("marks_obtained") : "";
                String status = rec.isMapped("result_status") ? rec.get("result_status") : "";
                String remarks = rec.isMapped("remarks") ? rec.get("remarks") : "";
                out.add(new RawParsedRow(rowNum, usn, marks, status, remarks, false));
            }
        }
        return out;
    }

    private List<RawParsedRow> parseXlsx(byte[] bytes) throws IOException {
        List<RawParsedRow> out = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Excel sheet is empty");
            }
            Map<String, Integer> colIdx = new HashMap<>();
            for (Cell cell : headerRow) {
                colIdx.put(formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT), cell.getColumnIndex());
            }
            if (!colIdx.containsKey("usn") || !colIdx.containsKey("result_status")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Excel sheet must contain 'usn' and 'result_status' headers");
            }
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                boolean hasFormula = hasFormulaCell(row, colIdx.values());
                String usn = readCell(row, colIdx.get("usn"), formatter);
                String marks = colIdx.containsKey("marks_obtained") ? readCell(row, colIdx.get("marks_obtained"), formatter) : "";
                String status = readCell(row, colIdx.get("result_status"), formatter);
                String remarks = colIdx.containsKey("remarks") ? readCell(row, colIdx.get("remarks"), formatter) : "";
                if (usn.isEmpty() && marks.isEmpty() && status.isEmpty() && remarks.isEmpty()) continue;
                out.add(new RawParsedRow(r + 1, usn, marks, status, remarks, hasFormula));
            }
        }
        return out;
    }

    private boolean hasFormulaCell(Row row, Iterable<Integer> indices) {
        for (int idx : indices) {
            Cell c = row.getCell(idx);
            if (c != null && c.getCellType() == CellType.FORMULA) {
                return true;
            }
        }
        return false;
    }

    private String readCell(Row row, Integer idx, DataFormatter formatter) {
        if (idx == null) return "";
        Cell c = row.getCell(idx);
        return c == null ? "" : formatter.formatCellValue(c).trim();
    }

    private boolean isUnsafeFormulaText(String value) {
        if (value == null) return false;
        String trimmed = value.trim();
        return !trimmed.isEmpty() && (trimmed.startsWith("=") || trimmed.startsWith("+") || trimmed.startsWith("@"));
    }

    private MarkResultStatus parseStatusSafe(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return MarkResultStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private BigDecimal parseDecimalSafe(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String sanitizeFilename(String filename) {
        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private record RawParsedRow(
            int rowNumber,
            String usn,
            String marksObtained,
            String resultStatus,
            String remarks,
            boolean hasFormula
    ) {}
}
