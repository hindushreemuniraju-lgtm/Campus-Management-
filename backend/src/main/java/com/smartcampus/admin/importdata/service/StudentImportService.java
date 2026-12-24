package com.smartcampus.admin.importdata.service;

import com.smartcampus.admin.importdata.domain.ImportBatchStatus;
import com.smartcampus.admin.importdata.persistence.entity.StudentImportBatchEntity;
import com.smartcampus.admin.importdata.persistence.entity.StudentImportRowEntity;
import com.smartcampus.admin.importdata.persistence.repository.StudentImportBatchJpaRepository;
import com.smartcampus.admin.importdata.persistence.repository.StudentImportRowJpaRepository;
import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.security.TokenUtil;
import com.smartcampus.student.persistence.entity.ParentEntity;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.persistence.entity.StudentParentEntity;
import com.smartcampus.student.persistence.repository.ParentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentParentJpaRepository;
import com.smartcampus.student.validation.DefaultUsnValidationPolicy;
import com.smartcampus.student.validation.UsnValidationPolicy;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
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
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Handles secure two-step CSV and Excel (.xlsx) bulk student registration.
 */
@Service
public class StudentImportService {

    public static final long MAX_FILE_BYTES = 5L * 1024L * 1024L;
    public static final int MAX_ROWS = 2500;
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);
    private static final List<String> REQUIRED_HEADERS = List.of(
            "usn", "first_name", "last_name", "date_of_birth",
            "department_code", "academic_year", "semester", "section",
            "student_email", "student_mobile"
    );

    private final StudentImportBatchJpaRepository batchRepository;
    private final StudentImportRowJpaRepository rowRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final AcademicYearJpaRepository academicYearRepository;
    private final SemesterJpaRepository semesterRepository;
    private final SectionJpaRepository sectionRepository;
    private final StudentJpaRepository studentRepository;
    private final StudentEnrollmentJpaRepository enrollmentRepository;
    private final ParentJpaRepository parentRepository;
    private final StudentParentJpaRepository studentParentRepository;
    private final UserJpaRepository userRepository;
    private final RoleJpaRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthAuditService auditService;
    private final Clock clock;
    private final UsnValidationPolicy usnPolicy = new DefaultUsnValidationPolicy();

    public StudentImportService(
            StudentImportBatchJpaRepository batchRepository,
            StudentImportRowJpaRepository rowRepository,
            DepartmentJpaRepository departmentRepository,
            AcademicYearJpaRepository academicYearRepository,
            SemesterJpaRepository semesterRepository,
            SectionJpaRepository sectionRepository,
            StudentJpaRepository studentRepository,
            StudentEnrollmentJpaRepository enrollmentRepository,
            ParentJpaRepository parentRepository,
            StudentParentJpaRepository studentParentRepository,
            UserJpaRepository userRepository,
            RoleJpaRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.batchRepository = batchRepository;
        this.rowRepository = rowRepository;
        this.departmentRepository = departmentRepository;
        this.academicYearRepository = academicYearRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.parentRepository = parentRepository;
        this.studentParentRepository = studentParentRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record ImportPreviewSummary(
            UUID batchId,
            String filename,
            int totalRows,
            int validRows,
            int invalidRows,
            ImportBatchStatus status,
            Instant expiresAt
    ) {}

    public record ImportCommitResult(
            UUID batchId,
            int importedCount,
            ImportBatchStatus status,
            Instant committedAt
    ) {}

    private record ParsedRow(
            int rowNumber,
            String usn,
            String firstName,
            String lastName,
            String dobText,
            String departmentCode,
            String academicYear,
            String semesterText,
            String sectionName,
            String studentEmail,
            String studentMobile,
            String parentName,
            String parentMobile,
            String parentRelationship,
            String parentConsentText
    ) {}

    @Transactional
    public ImportPreviewSummary previewUpload(MultipartFile file, UUID adminUserId, String adminIdentifier) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file must not be empty");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("File exceeds maximum allowed size of 5 MB");
        }

        String safeFilename = sanitizeFilename(file.getOriginalFilename());
        String lower = safeFilename.toLowerCase(Locale.ROOT);
        List<ParsedRow> parsedRows;
        if (lower.endsWith(".csv")) {
            parsedRows = parseCsv(file);
        } else if (lower.endsWith(".xlsx")) {
            parsedRows = parseExcel(file);
        } else {
            throw new IllegalArgumentException("Only .csv and .xlsx files are supported");
        }

        if (parsedRows.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file contains no student rows");
        }
        if (parsedRows.size() > MAX_ROWS) {
            throw new IllegalArgumentException("Uploaded file exceeds maximum row limit of " + MAX_ROWS);
        }

        // Preload lookup maps to avoid N+1 queries during validation
        Map<String, DepartmentEntity> deptMap = new HashMap<>();
        departmentRepository.findAll().forEach(d -> deptMap.put(d.getCode().value(), d));

        Map<String, AcademicYearEntity> yearMap = new HashMap<>();
        academicYearRepository.findAll().forEach(y -> yearMap.put(y.getYearLabel(), y));

        Map<String, SemesterEntity> semMap = new HashMap<>();
        semesterRepository.findAll().forEach(s ->
                semMap.put(s.getAcademicYear().getId() + ":" + s.getSemesterNumber(), s));

        Map<String, SectionEntity> secMap = new HashMap<>();
        sectionRepository.findAll().forEach(sec ->
                secMap.put(sec.getDepartment().getId() + ":" + sec.getSemester().getId() + ":" + sec.getSectionName(), sec));

        Set<String> seenUsnsInFile = new HashSet<>();
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock);

        UUID batchId = UUID.randomUUID();
        StudentImportBatchEntity batch = new StudentImportBatchEntity(
                batchId, adminUserId, safeFilename, parsedRows.size(), 0, 0,
                ImportBatchStatus.PREVIEW, now.plus(PREVIEW_TTL), now
        );

        List<StudentImportRowEntity> rowEntities = new ArrayList<>(parsedRows.size());
        int validCount = 0;
        int invalidCount = 0;

        for (ParsedRow raw : parsedRows) {
            List<String> errors = new ArrayList<>();
            String normUsn = raw.usn == null ? "" : raw.usn.trim().toUpperCase(Locale.ROOT);
            LocalDate parsedDob = null;
            Integer parsedSem = null;
            boolean consent = "true".equalsIgnoreCase(raw.parentConsentText)
                    || "yes".equalsIgnoreCase(raw.parentConsentText);

            if (normUsn.isEmpty()) {
                errors.add("USN is required");
            } else {
                try {
                    StudentUsn usnVo = new StudentUsn(normUsn);
                    if (!usnPolicy.isValid(usnVo)) {
                        errors.add("USN fails policy");
                    } else if (!seenUsnsInFile.add(normUsn)) {
                        errors.add("Duplicate USN in file");
                    } else if (studentRepository.existsByUsn(usnVo) || userRepository.existsByLoginIdentifier(normUsn)) {
                        errors.add("USN already exists in database");
                    }
                } catch (IllegalArgumentException ex) {
                    errors.add(ex.getMessage());
                }
            }

            if (isBlank(raw.firstName)) errors.add("First name is required");
            if (isBlank(raw.lastName)) errors.add("Last name is required");

            if (isBlank(raw.dobText)) {
                errors.add("Date of birth is required (YYYY-MM-DD)");
            } else {
                try {
                    parsedDob = LocalDate.parse(raw.dobText.trim());
                    if (parsedDob.isAfter(today)) {
                        errors.add("Date of birth cannot be in the future");
                    }
                } catch (DateTimeParseException ex) {
                    errors.add("Invalid DOB format (expected YYYY-MM-DD)");
                }
            }

            String deptCode = raw.departmentCode == null ? "" : raw.departmentCode.trim().toUpperCase(Locale.ROOT);
            DepartmentEntity dept = deptMap.get(deptCode);
            if (dept == null) {
                errors.add("Unknown department: " + deptCode);
            }

            AcademicYearEntity year = yearMap.get(raw.academicYear == null ? "" : raw.academicYear.trim());
            if (year == null) {
                errors.add("Unknown academic year: " + raw.academicYear);
            }

            if (isBlank(raw.semesterText)) {
                errors.add("Semester is required");
            } else {
                try {
                    parsedSem = Integer.parseInt(raw.semesterText.trim());
                } catch (NumberFormatException ex) {
                    errors.add("Invalid semester number");
                }
            }

            SemesterEntity sem = (year != null && parsedSem != null)
                    ? semMap.get(year.getId() + ":" + parsedSem)
                    : null;
            if (year != null && parsedSem != null && sem == null) {
                errors.add("Semester " + parsedSem + " not found for academic year");
            }

            String secName = raw.sectionName == null ? "" : raw.sectionName.trim().toUpperCase(Locale.ROOT);
            if (dept != null && sem != null) {
                SectionEntity sec = secMap.get(dept.getId() + ":" + sem.getId() + ":" + secName);
                if (sec == null) {
                    errors.add("Section " + secName + " not found for department/semester");
                }
            }

            if (isBlank(raw.studentEmail)) {
                errors.add("Student email is required");
            } else {
                try {
                    new EmailAddress(raw.studentEmail);
                } catch (IllegalArgumentException ex) {
                    errors.add("Invalid student email");
                }
            }

            if (isBlank(raw.studentMobile) || !raw.studentMobile.trim().matches("^\\+?[0-9]{10,15}$")) {
                errors.add("Invalid student mobile number");
            }

            if (!isBlank(raw.parentMobile) && !raw.parentMobile.trim().matches("^\\+?[0-9]{10,15}$")) {
                errors.add("Invalid parent mobile number");
            }

            boolean isValid = errors.isEmpty();
            if (isValid) validCount++;
            else invalidCount++;

            rowEntities.add(new StudentImportRowEntity(
                    UUID.randomUUID(),
                    batch,
                    raw.rowNumber,
                    normUsn,
                    safeTrim(raw.firstName),
                    safeTrim(raw.lastName),
                    parsedDob,
                    deptCode,
                    safeTrim(raw.academicYear),
                    parsedSem,
                    secName,
                    safeTrim(raw.studentEmail),
                    safeTrim(raw.studentMobile),
                    safeTrim(raw.parentName),
                    safeTrim(raw.parentMobile),
                    safeTrim(raw.parentRelationship),
                    consent,
                    isValid,
                    isValid ? null : String.join("; ", errors)
            ));
        }

        StudentImportBatchEntity finalBatch = new StudentImportBatchEntity(
                batchId, adminUserId, safeFilename, parsedRows.size(), validCount, invalidCount,
                ImportBatchStatus.PREVIEW, now.plus(PREVIEW_TTL), now
        );
        batchRepository.save(finalBatch);
        // Save rows referencing finalBatch
        List<StudentImportRowEntity> persistedRows = rowEntities.stream()
                .map(r -> new StudentImportRowEntity(
                        r.getId(), finalBatch, r.getRowNumber(), r.getUsn(), r.getFirstName(),
                        r.getLastName(), r.getDateOfBirth(), r.getDepartmentCode(),
                        r.getAcademicYearLabel(), r.getSemesterNumber(), r.getSectionName(),
                        r.getStudentEmail(), r.getStudentMobile(), r.getParentName(),
                        r.getParentMobile(), r.getParentRelationship(), r.isParentConsent(),
                        r.isValid(), r.getErrorMessage()
                ))
                .toList();
        rowRepository.saveAll(persistedRows);

        auditService.record(adminIdentifier, adminUserId, "BULK_IMPORT_PREVIEW", "SUCCESS",
                "Batch " + batchId + " rows=" + parsedRows.size() + " invalid=" + invalidCount);

        return new ImportPreviewSummary(
                batchId, safeFilename, parsedRows.size(), validCount, invalidCount,
                finalBatch.getStatus(), finalBatch.getExpiresAt()
        );
    }

    @Transactional(readOnly = true)
    public Page<StudentImportRowEntity> getBatchRows(UUID batchId, int page, int size) {
        return rowRepository.findByBatchIdOrderByRowNumberAsc(
                batchId,
                PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100))
        );
    }

    @Transactional
    public ImportCommitResult confirmImport(UUID batchId, UUID adminUserId, String adminIdentifier) {
        StudentImportBatchEntity batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new IllegalArgumentException("Import batch not found"));

        if (!batch.getUploadedByUserId().equals(adminUserId)) {
            throw new SecurityException("Only the uploading administrator can confirm this import batch");
        }
        if (batch.getStatus() == ImportBatchStatus.COMMITTED) {
            throw new IllegalStateException("Import batch has already been committed");
        }
        Instant now = clock.instant();
        if (!now.isBefore(batch.getExpiresAt())) {
            batch.markExpired();
            batchRepository.save(batch);
            throw new IllegalStateException("Import preview has expired; please re-upload");
        }
        if (batch.getInvalidRows() > 0) {
            throw new IllegalArgumentException("Cannot confirm batch while validation errors remain");
        }

        List<StudentImportRowEntity> rows = rowRepository.findByBatchIdOrderByRowNumberAsc(batchId);
        RoleEntity studentRole = roleRepository.findByName(UserRole.STUDENT)
                .orElseThrow(() -> new IllegalStateException("STUDENT role missing"));

        Map<String, DepartmentEntity> deptMap = new HashMap<>();
        departmentRepository.findAll().forEach(d -> deptMap.put(d.getCode().value(), d));
        Map<String, AcademicYearEntity> yearMap = new HashMap<>();
        academicYearRepository.findAll().forEach(y -> yearMap.put(y.getYearLabel(), y));
        Map<String, SemesterEntity> semMap = new HashMap<>();
        semesterRepository.findAll().forEach(s ->
                semMap.put(s.getAcademicYear().getId() + ":" + s.getSemesterNumber(), s));
        Map<String, SectionEntity> secMap = new HashMap<>();
        sectionRepository.findAll().forEach(sec ->
                secMap.put(sec.getDepartment().getId() + ":" + sec.getSemester().getId() + ":" + sec.getSectionName(), sec));

        LocalDate today = LocalDate.now(clock);
        List<StudentEntity> studentsToSave = new ArrayList<>(rows.size());
        List<StudentEnrollmentEntity> enrollmentsToSave = new ArrayList<>(rows.size());
        List<UserEntity> usersToSave = new ArrayList<>(rows.size());
        List<ParentEntity> parentsToSave = new ArrayList<>();
        List<StudentParentEntity> studentParentsToSave = new ArrayList<>();

        // Pre-hash a single placeholder random secret per batch? Better: generate unique random hash
        // using fast SecureRandom bytes or PasswordEncoder per student (for 2000 rows, BCrypt cost 12
        // would take ~200s; using unmatchable placeholder prefix "{LOCKED}" for PENDING_ACTIVATION
        // ensures no password can ever match until activation sets a real BCrypt hash!).
        for (StudentImportRowEntity row : rows) {
            StudentUsn usn = new StudentUsn(row.getUsn());
            if (studentRepository.existsByUsn(usn) || userRepository.existsByLoginIdentifier(usn.value())) {
                throw new IllegalStateException("Concurrent duplicate detected for USN: " + usn.value());
            }

            DepartmentEntity dept = deptMap.get(row.getDepartmentCode());
            AcademicYearEntity year = yearMap.get(row.getAcademicYearLabel());
            SemesterEntity sem = semMap.get(year.getId() + ":" + row.getSemesterNumber());
            SectionEntity sec = secMap.get(dept.getId() + ":" + sem.getId() + ":" + row.getSectionName());

            UUID studentId = UUID.randomUUID();
            StudentEntity student = new StudentEntity(
                    studentId,
                    usn,
                    row.getFirstName(),
                    row.getLastName(),
                    row.getDateOfBirth(),
                    new EmailAddress(row.getStudentEmail()),
                    row.getStudentMobile(),
                    StudentStatus.ACTIVE
            );
            studentsToSave.add(student);

            enrollmentsToSave.add(new StudentEnrollmentEntity(
                    UUID.randomUUID(),
                    student,
                    dept,
                    year,
                    sem,
                    sec,
                    today,
                    null,
                    true
            ));

            if (!isBlank(row.getParentName()) && !isBlank(row.getParentMobile())) {
                ParentEntity parent = new ParentEntity(
                        UUID.randomUUID(),
                        row.getParentName(),
                        row.getParentMobile(),
                        row.isParentConsent(),
                        row.isParentConsent() ? now : null
                );
                parentsToSave.add(parent);
                studentParentsToSave.add(new StudentParentEntity(
                        UUID.randomUUID(),
                        student,
                        parent,
                        isBlank(row.getParentRelationship()) ? "GUARDIAN" : row.getParentRelationship(),
                        true,
                        now
                ));
            }

            // Account starts PENDING_ACTIVATION; password hash is an unmatchable random token
            // until the student completes secure activation and sets a permanent BCrypt password.
            usersToSave.add(new UserEntity(
                    UUID.randomUUID(),
                    usn.value(),
                    "!PENDING!" + TokenUtil.sha256Hex(TokenUtil.generateRawToken()),
                    AccountStatus.PENDING_ACTIVATION,
                    true,
                    studentId,
                    null,
                    Set.of(studentRole)
            ));
        }

        studentRepository.saveAll(studentsToSave);
        enrollmentRepository.saveAll(enrollmentsToSave);
        if (!parentsToSave.isEmpty()) {
            parentRepository.saveAll(parentsToSave);
            studentParentRepository.saveAll(studentParentsToSave);
        }
        userRepository.saveAll(usersToSave);

        batch.markCommitted(now);
        batchRepository.save(batch);

        auditService.record(adminIdentifier, adminUserId, "BULK_IMPORT_COMMITTED", "SUCCESS",
                "Batch " + batchId + " committed students=" + studentsToSave.size());

        return new ImportCommitResult(batchId, studentsToSave.size(), batch.getStatus(), now);
    }

    @Transactional(readOnly = true)
    public String buildErrorReportCsv(UUID batchId) {
        List<StudentImportRowEntity> invalidRows = rowRepository.findByBatchIdAndValidFalseOrderByRowNumberAsc(batchId);
        StringBuilder sb = new StringBuilder("row_number,usn,error_message\n");
        for (StudentImportRowEntity row : invalidRows) {
            sb.append(row.getRowNumber()).append(',')
              .append(escapeCsvSafe(row.getUsn())).append(',')
              .append(escapeCsvSafe(row.getErrorMessage())).append('\n');
        }
        return sb.toString();
    }

    public byte[] generateTemplate(String format) {
        if ("xlsx".equalsIgnoreCase(format)) {
            try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                Sheet sheet = wb.createSheet("Students");
                Row header = sheet.createRow(0);
                List<String> cols = templateHeaders();
                for (int i = 0; i < cols.size(); i++) {
                    header.createCell(i).setCellValue(cols.get(i));
                }
                Row sample = sheet.createRow(1);
                List<String> values = templateSampleRow();
                for (int i = 0; i < values.size(); i++) {
                    sample.createCell(i).setCellValue(values.get(i));
                }
                wb.write(out);
                return out.toByteArray();
            } catch (IOException ex) {
                throw new IllegalStateException("Failed to generate Excel template", ex);
            }
        }
        String csv = String.join(",", templateHeaders()) + "\n" + String.join(",", templateSampleRow()) + "\n";
        return csv.getBytes(StandardCharsets.UTF_8);
    }

    private List<ParsedRow> parseCsv(MultipartFile file) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setIgnoreHeaderCase(true)
                     .setTrim(true)
                     .build()
                     .parse(reader)) {

            Map<String, Integer> headerMap = parser.getHeaderMap();
            validateHeaders(headerMap.keySet());

            List<ParsedRow> result = new ArrayList<>();
            int rowNum = 1;
            for (CSVRecord rec : parser) {
                rowNum++;
                result.add(new ParsedRow(
                        rowNum,
                        getCsvCell(rec, "usn"),
                        getCsvCell(rec, "first_name"),
                        getCsvCell(rec, "last_name"),
                        getCsvCell(rec, "date_of_birth"),
                        getCsvCell(rec, "department_code"),
                        getCsvCell(rec, "academic_year"),
                        getCsvCell(rec, "semester"),
                        getCsvCell(rec, "section"),
                        getCsvCell(rec, "student_email"),
                        getCsvCell(rec, "student_mobile"),
                        getCsvCellOptional(rec, "parent_name"),
                        getCsvCellOptional(rec, "parent_mobile"),
                        getCsvCellOptional(rec, "parent_relationship"),
                        getCsvCellOptional(rec, "parent_messaging_consent")
                ));
            }
            return result;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Failed to parse CSV file: " + ex.getMessage());
        }
    }

    private List<ParsedRow> parseExcel(MultipartFile file) {
        ZipSecureFile.setMinInflateRatio(0.01d);
        try (InputStream is = file.getInputStream(); Workbook workbook = new XSSFWorkbook(is)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("Excel workbook contains no sheets");
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                throw new IllegalArgumentException("Missing header row in Excel sheet");
            }

            Map<String, Integer> colIndex = new HashMap<>();
            for (Cell cell : headerRow) {
                String name = formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT);
                if (!name.isEmpty()) {
                    colIndex.put(name, cell.getColumnIndex());
                }
            }
            validateHeaders(colIndex.keySet());

            List<ParsedRow> result = new ArrayList<>();
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                result.add(new ParsedRow(
                        r + 1,
                        readExcelCell(row, colIndex.get("usn"), formatter),
                        readExcelCell(row, colIndex.get("first_name"), formatter),
                        readExcelCell(row, colIndex.get("last_name"), formatter),
                        readExcelDateOrText(row, colIndex.get("date_of_birth"), formatter),
                        readExcelCell(row, colIndex.get("department_code"), formatter),
                        readExcelCell(row, colIndex.get("academic_year"), formatter),
                        readExcelCell(row, colIndex.get("semester"), formatter),
                        readExcelCell(row, colIndex.get("section"), formatter),
                        readExcelCell(row, colIndex.get("student_email"), formatter),
                        readExcelCell(row, colIndex.get("student_mobile"), formatter),
                        readExcelCell(row, colIndex.get("parent_name"), formatter),
                        readExcelCell(row, colIndex.get("parent_mobile"), formatter),
                        readExcelCell(row, colIndex.get("parent_relationship"), formatter),
                        readExcelCell(row, colIndex.get("parent_messaging_consent"), formatter)
                ));
            }
            return result;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Malformed or unsupported Excel file");
        }
    }

    private void validateHeaders(Set<String> presentHeaders) {
        Set<String> normalized = new HashSet<>();
        for (String h : presentHeaders) {
            normalized.add(h.trim().toLowerCase(Locale.ROOT));
        }
        for (String required : REQUIRED_HEADERS) {
            if (!normalized.contains(required)) {
                throw new IllegalArgumentException("Missing required column header: " + required);
            }
        }
    }

    private String readExcelCell(Row row, Integer idx, DataFormatter formatter) {
        if (idx == null) return "";
        Cell cell = row.getCell(idx);
        if (cell == null) return "";
        if (cell.getCellType() == CellType.FORMULA) {
            throw new IllegalArgumentException("Formula cells are not permitted in uploaded spreadsheets");
        }
        String val = formatter.formatCellValue(cell).trim();
        rejectFormulaPrefix(val);
        return val;
    }

    private String readExcelDateOrText(Row row, Integer idx, DataFormatter formatter) {
        if (idx == null) return "";
        Cell cell = row.getCell(idx);
        if (cell == null) return "";
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate().toString();
        }
        return readExcelCell(row, idx, formatter);
    }

    private String getCsvCell(CSVRecord rec, String header) {
        String val = rec.get(header);
        rejectFormulaPrefix(val);
        return val;
    }

    private String getCsvCellOptional(CSVRecord rec, String header) {
        if (!rec.isMapped(header)) return "";
        String val = rec.get(header);
        rejectFormulaPrefix(val);
        return val;
    }

    private void rejectFormulaPrefix(String val) {
        if (val != null && !val.isEmpty()) {
            char first = val.trim().charAt(0);
            if (first == '=' || first == '@') {
                throw new IllegalArgumentException("Spreadsheet formula prefixes (=, @) are not permitted");
            }
        }
    }

    private String escapeCsvSafe(String value) {
        if (value == null) return "\"\"";
        String safe = value;
        if (!safe.isEmpty() && ("=+-@\t\r".indexOf(safe.charAt(0)) >= 0)) {
            safe = "'" + safe;
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) return "upload.csv";
        String base = raw.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) base = base.substring(slash + 1);
        return base.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private List<String> templateHeaders() {
        return List.of(
                "usn", "first_name", "last_name", "date_of_birth",
                "department_code", "academic_year", "semester", "section",
                "student_email", "student_mobile", "parent_name",
                "parent_mobile", "parent_relationship", "parent_messaging_consent"
        );
    }

    private List<String> templateSampleRow() {
        return List.of(
                "1XX26CS001", "Rahul", "Kumar", "2007-08-15",
                "CSE", "2026-27", "3", "A",
                "rahul.kumar@example.edu", "+919000000001", "Suresh Kumar",
                "+919000000011", "FATHER", "false"
        );
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private String safeTrim(String s) {
        return s == null ? null : s.trim();
    }
}
