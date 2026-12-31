package com.smartcampus.timetable.service;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.domain.TeacherStatus;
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
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.TimetableStatus;
import com.smartcampus.timetable.domain.UploadBatchStatus;
import com.smartcampus.timetable.dto.TimetableDtos.ConfirmTimetableUploadRequest;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableConflictDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableSummaryDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableUploadPreviewDto;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableUploadRowErrorDto;
import com.smartcampus.timetable.dto.TimetableDtos.UploadPreviewRowDto;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableUploadBatchEntity;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableUploadBatchJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableVersionJpaRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
public class TimetableImportService {

    private static final List<String> REQUIRED_HEADERS = List.of(
            "academic_year", "department_code", "semester", "section",
            "day_of_week", "period_number", "subject_code", "faculty_id",
            "classroom_code", "class_type"
    );

    private record ParsedTimetableRow(
            int rowNumber,
            DayOfWeek dayOfWeek,
            PeriodConfigurationEntity period,
            SubjectEntity subject,
            FacultyAssignmentEntity assignment,
            ClassroomEntity classroom,
            ClassType classType
    ) {}

    private record CachedUploadPreview(
            String filename,
            List<ParsedTimetableRow> rows,
            LocalDate effectiveFrom,
            LocalDate effectiveTo
    ) {}

    private final Map<UUID, CachedUploadPreview> pendingBatches = new ConcurrentHashMap<>();

    private final long maxFileBytes;
    private final int maxRows;
    private final TimetableUploadBatchJpaRepository batchRepository;
    private final TimetableVersionJpaRepository versionRepository;
    private final TimetableEntryJpaRepository entryRepository;
    private final PeriodConfigurationJpaRepository periodRepository;
    private final ClassroomJpaRepository classroomRepository;
    private final AcademicYearJpaRepository yearRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final SemesterJpaRepository semesterRepository;
    private final SectionJpaRepository sectionRepository;
    private final SubjectJpaRepository subjectRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final TimetableConflictService conflictService;
    private final TimetableManagementService managementService;
    private final AuthAuditService auditService;
    private final Clock clock;

    public TimetableImportService(
            @Value("${smartcampus.timetable.upload.max-file-bytes:5242880}") long maxFileBytes,
            @Value("${smartcampus.timetable.upload.max-rows:1000}") int maxRows,
            TimetableUploadBatchJpaRepository batchRepository,
            TimetableVersionJpaRepository versionRepository,
            TimetableEntryJpaRepository entryRepository,
            PeriodConfigurationJpaRepository periodRepository,
            ClassroomJpaRepository classroomRepository,
            AcademicYearJpaRepository yearRepository,
            DepartmentJpaRepository departmentRepository,
            SemesterJpaRepository semesterRepository,
            SectionJpaRepository sectionRepository,
            SubjectJpaRepository subjectRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            TimetableConflictService conflictService,
            TimetableManagementService managementService,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.maxFileBytes = maxFileBytes;
        this.maxRows = maxRows;
        this.batchRepository = batchRepository;
        this.versionRepository = versionRepository;
        this.entryRepository = entryRepository;
        this.periodRepository = periodRepository;
        this.classroomRepository = classroomRepository;
        this.yearRepository = yearRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.assignmentRepository = assignmentRepository;
        this.conflictService = conflictService;
        this.managementService = managementService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public TimetableUploadPreviewDto previewUpload(
            MultipartFile file,
            UUID academicYearId,
            UUID departmentId,
            UUID semesterId,
            UUID sectionId,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            String adminIdentifier
    ) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is empty");
        }
        if (file.getSize() > maxFileBytes) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File exceeds maximum allowed size");
        }
        if (effectiveTo.isBefore(effectiveFrom)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "effectiveTo must be on or after effectiveFrom");
        }

        String safeFilename = sanitizeFilename(file.getOriginalFilename());
        String lower = safeFilename.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".csv") && !lower.endsWith(".xlsx")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only .csv and .xlsx files are supported");
        }

        AcademicYearEntity year = yearRepository.findById(academicYearId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year not found"));
        TimetableManagementService.validateDatesWithinAcademicPeriod(effectiveFrom, effectiveTo, year);
        DepartmentEntity dept = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department not found"));
        SemesterEntity sem = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Semester not found"));
        SectionEntity sec = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Section not found"));

        List<Map<String, String>> rawRows;
        List<TimetableUploadRowErrorDto> errors = new ArrayList<>();
        try {
            rawRows = lower.endsWith(".csv") ? parseCsv(file, errors) : parseXlsx(file, errors);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read uploaded spreadsheet");
        }

        if (rawRows.size() > maxRows) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Row count exceeds maximum allowed limit (" + maxRows + ")");
        }

        List<ParsedTimetableRow> parsedRows = new ArrayList<>();
        List<UploadPreviewRowDto> previewEntries = new ArrayList<>();
        Set<String> seenSlots = new HashSet<>();

        List<FacultyAssignmentEntity> sectionAssignments = assignmentRepository.findBySectionIdAndActiveTrue(sec.getId());
        Map<String, PeriodConfigurationEntity> periodByNum = new HashMap<>();
        periodRepository.findAll().forEach(p -> periodByNum.put(String.valueOf(p.getPeriodNumber()), p));
        Map<String, ClassroomEntity> roomByCode = new HashMap<>();
        classroomRepository.findAll().forEach(c -> roomByCode.put(c.getRoomCode().toUpperCase(Locale.ROOT), c));
        Map<String, SubjectEntity> subjectByCode = new HashMap<>();
        subjectRepository.findAll().forEach(s -> subjectByCode.put(s.getCode().value().toUpperCase(Locale.ROOT), s));

        for (int idx = 0; idx < rawRows.size(); idx++) {
            int rowNum = idx + 2;
            Map<String, String> row = rawRows.get(idx);
            validateRow(rowNum, row, year, dept, sem, sec, periodByNum, roomByCode, subjectByCode,
                    sectionAssignments, seenSlots, errors, parsedRows, previewEntries);
        }

        TimetableVersionEntity virtualDraft = new TimetableVersionEntity(
                UUID.randomUUID(), year, sem, dept, sec, 1,
                effectiveFrom, effectiveTo, TimetableStatus.DRAFT, adminIdentifier
        );
        List<TimetableEntryEntity> virtualEntries = parsedRows.stream()
                .map(r -> new TimetableEntryEntity(
                        UUID.randomUUID(), virtualDraft, r.dayOfWeek(), r.period(),
                        r.period().getStartTime(), r.period().getEndTime(),
                        r.subject(), r.assignment(), r.classroom(), r.classType(), null))
                .toList();

        List<TimetableConflictDto> conflicts = conflictService.validateVersion(virtualDraft, virtualEntries);

        int total = rawRows.size();
        int invalidCount = (int) errors.stream().map(TimetableUploadRowErrorDto::rowNumber).distinct().count();
        int validCount = Math.max(0, total - invalidCount);
        boolean ready = errors.isEmpty() && conflicts.isEmpty() && !parsedRows.isEmpty();

        UUID batchId = UUID.randomUUID();
        UploadBatchStatus status = ready ? UploadBatchStatus.PREVIEWED : UploadBatchStatus.FAILED;
        String summary = "Total: " + total + ", Valid: " + validCount + ", Errors: " + errors.size() + ", Conflicts: " + conflicts.size();

        batchRepository.save(new TimetableUploadBatchEntity(
                batchId, safeFilename, adminIdentifier, clock.instant(),
                total, validCount, invalidCount, status, summary, null
        ));

        if (ready) {
            pendingBatches.put(batchId, new CachedUploadPreview(safeFilename, parsedRows, effectiveFrom, effectiveTo));
        }
        auditService.record(adminIdentifier, batchId, "TIMETABLE_UPLOAD_PREVIEW", ready ? "SUCCESS" : "VALIDATION_FAILED", summary);

        return new TimetableUploadPreviewDto(
                batchId, safeFilename, total, validCount, invalidCount, ready,
                errors, conflicts, previewEntries
        );
    }

    @Transactional
    public TimetableSummaryDto confirmUpload(ConfirmTimetableUploadRequest req, String adminIdentifier) {
        CachedUploadPreview cached = pendingBatches.remove(req.batchId());
        if (cached == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload preview batch not found, expired, or failed validation");
        }
        TimetableUploadBatchEntity batch = batchRepository.findById(req.batchId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Upload batch not found"));

        AcademicYearEntity year = yearRepository.findById(req.academicYearId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Academic year not found"));
        LocalDate effFrom = cached.effectiveFrom() != null ? cached.effectiveFrom() : req.effectiveFrom();
        LocalDate effTo = cached.effectiveTo() != null ? cached.effectiveTo() : req.effectiveTo();
        if (req.effectiveFrom() != null && cached.effectiveFrom() != null && !req.effectiveFrom().equals(cached.effectiveFrom())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Effective From (" + req.effectiveFrom() + ") must match previewed date (" + cached.effectiveFrom() + "). Re-run preview to change dates.");
        }
        if (req.effectiveTo() != null && cached.effectiveTo() != null && !req.effectiveTo().equals(cached.effectiveTo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Effective To (" + req.effectiveTo() + ") must match previewed date (" + cached.effectiveTo() + "). Re-run preview to change dates.");
        }
        TimetableManagementService.validateDatesWithinAcademicPeriod(effFrom, effTo, year);
        DepartmentEntity dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department not found"));
        SemesterEntity sem = semesterRepository.findById(req.semesterId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Semester not found"));
        SectionEntity sec = sectionRepository.findById(req.sectionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Section not found"));

        int nextVersion = versionRepository.findMaxVersionNumber(sec.getId(), year.getId()) + 1;
        TimetableVersionEntity savedVersion = versionRepository.save(new TimetableVersionEntity(
                UUID.randomUUID(), year, sem, dept, sec, nextVersion,
                effFrom, effTo, TimetableStatus.DRAFT, adminIdentifier
        ));

        for (ParsedTimetableRow r : cached.rows()) {
            entryRepository.save(new TimetableEntryEntity(
                    UUID.randomUUID(), savedVersion, r.dayOfWeek(), r.period(),
                    r.period().getStartTime(), r.period().getEndTime(),
                    r.subject(), r.assignment(), r.classroom(), r.classType(), null
            ));
        }

        batch.markConfirmed(savedVersion.getId(), "Saved as DRAFT v" + nextVersion + " (" + cached.rows().size() + " entries)");
        batchRepository.save(batch);
        auditService.record(adminIdentifier, savedVersion.getId(), "TIMETABLE_UPLOAD_CONFIRMED", "SUCCESS",
                cached.filename() + " -> DRAFT v" + nextVersion);

        return managementService.toSummary(savedVersion, cached.rows().size());
    }

    public byte[] generateCsvTemplate() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVPrinter printer = new CSVPrinter(
                new java.io.OutputStreamWriter(out, StandardCharsets.UTF_8),
                CSVFormat.DEFAULT.builder().setHeader(REQUIRED_HEADERS.toArray(String[]::new)).build())) {
            printer.printRecord("2026-27", "CSE", "3", "A", "MONDAY", "1", "CS301", "FAC101", "C-301", "LECTURE");
            printer.printRecord("2026-27", "CSE", "3", "A", "TUESDAY", "2", "CS302", "FAC102", "LAB-1", "LAB");
        }
        return out.toByteArray();
    }

    public byte[] generateExcelTemplate() throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("TimetableTemplate");
            Row header = sheet.createRow(0);
            for (int i = 0; i < REQUIRED_HEADERS.size(); i++) {
                header.createCell(i).setCellValue(REQUIRED_HEADERS.get(i));
            }
            Row sample = sheet.createRow(1);
            String[] values = {"2026-27", "CSE", "3", "A", "MONDAY", "1", "CS301", "FAC101", "C-301", "LECTURE"};
            for (int i = 0; i < values.length; i++) {
                sample.createCell(i).setCellValue(values[i]);
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    public String sanitizeCsvCell(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        if (trimmed.startsWith("=") || trimmed.startsWith("+") || trimmed.startsWith("-") || trimmed.startsWith("@")) {
            return "'" + trimmed;
        }
        return trimmed;
    }

    private void validateRow(
            int rowNum,
            Map<String, String> row,
            AcademicYearEntity year,
            DepartmentEntity dept,
            SemesterEntity sem,
            SectionEntity sec,
            Map<String, PeriodConfigurationEntity> periodByNum,
            Map<String, ClassroomEntity> roomByCode,
            Map<String, SubjectEntity> subjectByCode,
            List<FacultyAssignmentEntity> sectionAssignments,
            Set<String> seenSlots,
            List<TimetableUploadRowErrorDto> errors,
            List<ParsedTimetableRow> parsedRows,
            List<UploadPreviewRowDto> previewEntries
    ) {
        String rowYear = row.getOrDefault("academic_year", "").trim();
        String rowDept = row.getOrDefault("department_code", "").trim().toUpperCase(Locale.ROOT);
        String rowSem = row.getOrDefault("semester", "").trim();
        String rowSec = row.getOrDefault("section", "").trim().toUpperCase(Locale.ROOT);
        String rowDay = row.getOrDefault("day_of_week", "").trim().toUpperCase(Locale.ROOT);
        String rowPeriod = row.getOrDefault("period_number", "").trim();
        String rowSubject = row.getOrDefault("subject_code", "").trim().toUpperCase(Locale.ROOT);
        String rowFaculty = row.getOrDefault("faculty_id", "").trim().toUpperCase(Locale.ROOT);
        String rowRoom = row.getOrDefault("classroom_code", "").trim().toUpperCase(Locale.ROOT);
        String rowType = row.getOrDefault("class_type", "").trim().toUpperCase(Locale.ROOT);

        boolean ok = true;
        if (!rowYear.equalsIgnoreCase(year.getYearLabel())) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "academic_year", "Does not match selected academic year " + year.getYearLabel()));
            ok = false;
        }
        if (!rowDept.equalsIgnoreCase(dept.getCode().value())) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "department_code", "Does not match selected department " + dept.getCode().value()));
            ok = false;
        }
        if (!rowSem.equals(String.valueOf(sem.getSemesterNumber()))) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "semester", "Does not match selected semester " + sem.getSemesterNumber()));
            ok = false;
        }
        if (!rowSec.equalsIgnoreCase(sec.getSectionName())) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "section", "Does not match selected section " + sec.getSectionName()));
            ok = false;
        }

        DayOfWeek day = null;
        try {
            day = DayOfWeek.valueOf(rowDay);
            if (day == DayOfWeek.SUNDAY) {
                errors.add(new TimetableUploadRowErrorDto(rowNum, "day_of_week", "Sunday scheduling is not allowed"));
                ok = false;
            }
        } catch (IllegalArgumentException ex) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "day_of_week", "Invalid day_of_week: " + rowDay));
            ok = false;
        }

        PeriodConfigurationEntity period = periodByNum.get(rowPeriod);
        if (period == null || !period.isActive()) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "period_number", "Unknown or inactive period: " + rowPeriod));
            ok = false;
        } else if (period.getPeriodType() == PeriodType.BREAK) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "period_number", "Cannot schedule class during BREAK period"));
            ok = false;
        }

        SubjectEntity subject = subjectByCode.get(rowSubject);
        if (subject == null || !subject.isActive()) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "subject_code", "Unknown or inactive subject: " + rowSubject));
            ok = false;
        }

        ClassroomEntity room = roomByCode.get(rowRoom);
        if (room == null || !room.isActive()) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "classroom_code", "Unknown or inactive classroom: " + rowRoom));
            ok = false;
        }

        ClassType classType = null;
        try {
            classType = ClassType.valueOf(rowType);
        } catch (IllegalArgumentException ex) {
            errors.add(new TimetableUploadRowErrorDto(rowNum, "class_type", "Invalid class_type (expected LECTURE, LAB, or TUTORIAL)"));
            ok = false;
        }

        FacultyAssignmentEntity assignment = null;
        if (subject != null) {
            assignment = sectionAssignments.stream()
                    .filter(fa -> fa.getSubject().getId().equals(subject.getId())
                            && fa.getTeacher().getFacultyId().value().equalsIgnoreCase(rowFaculty)
                            && fa.getTeacher().getTeacherStatus() == TeacherStatus.ACTIVE)
                    .findFirst()
                    .orElse(null);
            if (assignment == null) {
                errors.add(new TimetableUploadRowErrorDto(rowNum, "faculty_id",
                        "Lecturer " + rowFaculty + " has no active assignment for " + rowSubject + " in this section"));
                ok = false;
            }
        }

        if (day != null && period != null) {
            String slotKey = day + ":" + period.getPeriodNumber();
            if (!seenSlots.add(slotKey)) {
                errors.add(new TimetableUploadRowErrorDto(rowNum, "period_number", "Duplicate slot in upload file: " + slotKey));
                ok = false;
            }
        }

        if (ok && day != null && period != null && subject != null && assignment != null && room != null && classType != null) {
            parsedRows.add(new ParsedTimetableRow(rowNum, day, period, subject, assignment, room, classType));
            previewEntries.add(new UploadPreviewRowDto(
                    rowNum, day, period.getPeriodNumber(), subject.getCode().value(),
                    assignment.getTeacher().getFacultyId().value(), room.getRoomCode(), classType
            ));
        }
    }

    private List<Map<String, String>> parseCsv(MultipartFile file, List<TimetableUploadRowErrorDto> errors) throws IOException {
        List<Map<String, String>> rows = new ArrayList<>();
        try (CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setTrim(true).build()
                .parse(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            Map<String, Integer> headerMap = parser.getHeaderMap();
            for (String req : REQUIRED_HEADERS) {
                if (headerMap == null || !headerMap.containsKey(req)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing required CSV column: " + req);
                }
            }
            for (CSVRecord rec : parser) {
                Map<String, String> row = new HashMap<>();
                for (String h : REQUIRED_HEADERS) {
                    String val = rec.get(h);
                    if (isFormula(val)) {
                        errors.add(new TimetableUploadRowErrorDto((int) rec.getRecordNumber() + 1, h, "Spreadsheet formula is rejected for security"));
                    }
                    row.put(h, val == null ? "" : val);
                }
                rows.add(row);
            }
        }
        return rows;
    }

    private List<Map<String, String>> parseXlsx(MultipartFile file, List<TimetableUploadRowErrorDto> errors) throws IOException {
        List<Map<String, String>> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (Workbook wb = new XSSFWorkbook(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Excel sheet is empty");
            }
            Row headerRow = sheet.getRow(0);
            Map<String, Integer> colIdx = new HashMap<>();
            for (int c = 0; c < headerRow.getLastCellNum(); c++) {
                String name = formatter.formatCellValue(headerRow.getCell(c)).trim().toLowerCase(Locale.ROOT);
                if (!name.isEmpty()) colIdx.put(name, c);
            }
            for (String req : REQUIRED_HEADERS) {
                if (!colIdx.containsKey(req)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing required Excel column: " + req);
                }
            }
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                Map<String, String> map = new HashMap<>();
                boolean allBlank = true;
                for (String h : REQUIRED_HEADERS) {
                    Cell cell = row.getCell(colIdx.get(h));
                    if (cell != null && cell.getCellType() == CellType.FORMULA) {
                        errors.add(new TimetableUploadRowErrorDto(r + 1, h, "Spreadsheet formula is rejected for security"));
                    }
                    String val = cell == null ? "" : formatter.formatCellValue(cell).trim();
                    if (!val.isEmpty()) allBlank = false;
                    if (isFormula(val)) {
                        errors.add(new TimetableUploadRowErrorDto(r + 1, h, "Spreadsheet formula is rejected for security"));
                    }
                    map.put(h, val);
                }
                if (!allBlank) rows.add(map);
            }
        }
        return rows;
    }

    private boolean isFormula(String value) {
        if (value == null) return false;
        String trimmed = value.trim();
        return trimmed.startsWith("=") || trimmed.startsWith("+") || trimmed.startsWith("-") || trimmed.startsWith("@");
    }

    private String sanitizeFilename(String original) {
        if (original == null || original.isBlank()) return "timetable_upload.csv";
        String base = original.replace("\\", "/");
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);
        return base.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
