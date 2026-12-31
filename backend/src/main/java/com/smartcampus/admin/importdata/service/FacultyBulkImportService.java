package com.smartcampus.admin.importdata.service;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.auth.service.AuthService;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Bulk CSV/XLSX import service for faculty accounts (PENDING_ACTIVATION)
 * and faculty-subject assignments, reusing existing domain repositories and activation tokens.
 */
@Service
public class FacultyBulkImportService {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_ROWS = 1000;
    private static final Duration BATCH_TTL = Duration.ofMinutes(30);
    private static final Pattern MOBILE_PATTERN = Pattern.compile("^\\+?[0-9\\-\\s]{7,20}$");

    private final TeacherJpaRepository teacherRepository;
    private final UserJpaRepository userRepository;
    private final RoleJpaRepository roleRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final SubjectJpaRepository subjectRepository;
    private final AcademicYearJpaRepository academicYearRepository;
    private final SectionJpaRepository sectionRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;
    private final AuthAuditService auditService;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Value("${smartcampus.security.expose-dev-tokens:true}")
    private boolean exposeDevTokens = true;

    private final Map<UUID, FacultyBatch> facultyBatches = new ConcurrentHashMap<>();
    private final Map<UUID, AssignmentBatch> assignmentBatches = new ConcurrentHashMap<>();

    public FacultyBulkImportService(
            TeacherJpaRepository teacherRepository,
            UserJpaRepository userRepository,
            RoleJpaRepository roleRepository,
            DepartmentJpaRepository departmentRepository,
            SubjectJpaRepository subjectRepository,
            AcademicYearJpaRepository academicYearRepository,
            SectionJpaRepository sectionRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            AuthService authService,
            PasswordEncoder passwordEncoder,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.teacherRepository = teacherRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.departmentRepository = departmentRepository;
        this.subjectRepository = subjectRepository;
        this.academicYearRepository = academicYearRepository;
        this.sectionRepository = sectionRepository;
        this.assignmentRepository = assignmentRepository;
        this.authService = authService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.clock = clock;
    }

    public record FacultyRowDto(
            int rowNumber,
            String facultyId,
            String firstName,
            String lastName,
            String email,
            String mobileNumber,
            String departmentCode,
            String designation,
            String joiningDate,
            String status,
            boolean valid,
            String errorMessage
    ) {}

    public record FacultyPreviewSummary(
            UUID batchId,
            String filename,
            int totalRecords,
            int validRecords,
            int duplicateRecords,
            int invalidRecords,
            List<FacultyRowDto> rows
    ) {}

    public record IssuedFacultyActivation(String facultyId, String devActivationToken) {}

    public record FacultyImportResult(
            UUID batchId,
            int totalRecords,
            int successfulRegistrations,
            int duplicateRecords,
            int invalidRecords,
            int failedRecords,
            List<IssuedFacultyActivation> activations
    ) {}

    public record AssignmentRowDto(
            int rowNumber,
            String facultyId,
            String subjectCode,
            String academicYear,
            String departmentCode,
            Integer semesterNumber,
            String sectionName,
            String status,
            boolean valid,
            String errorMessage
    ) {}

    public record AssignmentPreviewSummary(
            UUID batchId,
            String filename,
            int totalRecords,
            int validRecords,
            int duplicateRecords,
            int invalidRecords,
            List<AssignmentRowDto> rows
    ) {}

    public record AssignmentImportResult(
            UUID batchId,
            int totalRecords,
            int successfulRegistrations,
            int duplicateRecords,
            int invalidRecords,
            int failedRecords
    ) {}

    private record FacultyBatch(
            UUID batchId,
            UUID adminUserId,
            String filename,
            Instant expiresAt,
            List<FacultyRowDto> rows,
            int duplicateRecords,
            int invalidRecords
    ) {}

    private record AssignmentBatch(
            UUID batchId,
            UUID adminUserId,
            String filename,
            Instant expiresAt,
            List<AssignmentRowDto> rows,
            int duplicateRecords,
            int invalidRecords
    ) {}

    public byte[] generateFacultyTemplate(String format) {
        String[] headers = {
                "faculty_id", "first_name", "last_name", "email",
                "mobile_number", "department_code", "designation", "joining_date"
        };
        List<String[]> sampleRows = List.of(
                new String[]{"FAC901", "Aarav", "Menon", "aarav.menon@smartcampus.edu", "+919845000901", "CSE", "Professor", "2024-08-01"},
                new String[]{"FAC902", "Meera", "Nair", "meera.nair@smartcampus.edu", "+919845000902", "CSE", "Assistant Professor", "2025-01-15"}
        );
        return buildTemplateBytes("FacultyTemplate", headers, sampleRows, format);
    }

    public byte[] generateAssignmentTemplate(String format) {
        String[] headers = {
                "faculty_id", "subject_code", "academic_year",
                "department_code", "semester", "section"
        };
        List<String[]> sampleRows = List.of(
                new String[]{"FAC901", "1BCS301", "2026-27", "CSE", "3", "A"},
                new String[]{"FAC902", "1BCS305", "2026-27", "CSE", "3", "A"}
        );
        return buildTemplateBytes("AssignmentsTemplate", headers, sampleRows, format);
    }

    @Transactional(readOnly = true)
    public FacultyPreviewSummary previewFacultyUpload(MultipartFile file, UUID adminUserId, String adminIdentifier) {
        purgeExpired();
        validateUploadFile(file);
        List<Map<String, String>> rawRows = parseSpreadsheetOrCsv(file);

        Set<String> seenIds = new HashSet<>();
        Set<String> seenEmails = new HashSet<>();
        List<FacultyRowDto> evaluated = new ArrayList<>();
        int valid = 0;
        int duplicates = 0;
        int invalid = 0;

        for (int i = 0; i < rawRows.size(); i++) {
            Map<String, String> r = rawRows.get(i);
            int rowNum = i + 2;
            String facultyId = getAny(r, "faculty_id", "facultyid", "id").toUpperCase(Locale.ROOT);
            String firstName = getAny(r, "first_name", "firstname");
            String lastName = getAny(r, "last_name", "lastname");
            String email = getAny(r, "email", "institutional_email").toLowerCase(Locale.ROOT);
            String mobile = getAny(r, "mobile_number", "mobile", "phone");
            String deptCode = getAny(r, "department_code", "department", "dept").toUpperCase(Locale.ROOT);
            String designation = getAny(r, "designation", "role");
            String joiningDate = getAny(r, "joining_date", "joiningdate");

            List<String> errs = new ArrayList<>();
            boolean isDuplicate = false;

            if (facultyId.isBlank()) errs.add("Faculty ID is required");
            if (firstName.isBlank()) errs.add("First name is required");
            if (lastName.isBlank()) errs.add("Last name is required");
            if (email.isBlank()) errs.add("Email is required");
            if (mobile.isBlank()) errs.add("Mobile number is required");
            if (deptCode.isBlank()) errs.add("Department code is required");
            if (designation.isBlank()) errs.add("Designation is required");

            if (!facultyId.isBlank()) {
                try {
                    FacultyId fid = new FacultyId(facultyId);
                    if (!seenIds.add(facultyId)) {
                        errs.add("Duplicate Faculty ID in file: " + facultyId);
                        isDuplicate = true;
                    } else if (teacherRepository.existsByFacultyId(fid) || userRepository.existsByLoginIdentifier(facultyId)) {
                        errs.add("Faculty account already exists: " + facultyId);
                        isDuplicate = true;
                    }
                } catch (IllegalArgumentException ex) {
                    errs.add("Invalid Faculty ID format: " + facultyId);
                }
            }

            if (!email.isBlank()) {
                try {
                    EmailAddress ea = new EmailAddress(email);
                    if (!seenEmails.add(email)) {
                        errs.add("Duplicate email in file: " + email);
                        isDuplicate = true;
                    } else if (teacherRepository.existsByEmail(ea)) {
                        errs.add("Email already registered: " + email);
                        isDuplicate = true;
                    }
                } catch (IllegalArgumentException ex) {
                    errs.add("Invalid email format: " + email);
                }
            }

            if (!mobile.isBlank() && !MOBILE_PATTERN.matcher(mobile).matches()) {
                errs.add("Invalid mobile number format: " + mobile);
            }

            if (!deptCode.isBlank()) {
                try {
                    if (departmentRepository.findByCode(new DepartmentCode(deptCode)).isEmpty()) {
                        errs.add("Unknown department code: " + deptCode);
                    }
                } catch (IllegalArgumentException ex) {
                    errs.add("Invalid department code: " + deptCode);
                }
            }

            if (!joiningDate.isBlank()) {
                try {
                    LocalDate.parse(joiningDate);
                } catch (Exception ex) {
                    errs.add("Invalid joining date (expected YYYY-MM-DD): " + joiningDate);
                }
            }

            boolean rowValid = errs.isEmpty();
            String status = rowValid ? "VALID" : (isDuplicate ? "DUPLICATE" : "INVALID");
            if (rowValid) valid++;
            else if (isDuplicate) duplicates++;
            else invalid++;

            evaluated.add(new FacultyRowDto(
                    rowNum, facultyId, firstName, lastName, email, mobile,
                    deptCode, designation, joiningDate, status, rowValid, String.join("; ", errs)
            ));
        }

        UUID batchId = UUID.randomUUID();
        facultyBatches.put(batchId, new FacultyBatch(
                batchId, adminUserId, file.getOriginalFilename(),
                clock.instant().plus(BATCH_TTL), evaluated, duplicates, invalid
        ));
        auditService.record(adminIdentifier, batchId, "FACULTY_BULK_PREVIEW", "SUCCESS",
                "Rows=" + evaluated.size() + ", Valid=" + valid + ", Dup=" + duplicates + ", Invalid=" + invalid);

        return new FacultyPreviewSummary(
                batchId, file.getOriginalFilename(), evaluated.size(), valid, duplicates, invalid, evaluated
        );
    }

    @Transactional
    public FacultyImportResult confirmFacultyImport(UUID batchId, UUID adminUserId, String adminIdentifier) {
        FacultyBatch batch = facultyBatches.remove(batchId);
        if (batch == null || batch.expiresAt().isBefore(clock.instant())) {
            throw new IllegalStateException("Import preview batch not found or expired. Upload the file again.");
        }
        if (!batch.adminUserId().equals(adminUserId)) {
            throw new SecurityException("You are not authorized to confirm this import batch.");
        }

        RoleEntity teacherRole = roleRepository.findByName(UserRole.TEACHER)
                .orElseThrow(() -> new IllegalStateException("TEACHER role missing"));

        int success = 0;
        int duplicates = batch.duplicateRecords();
        int failed = 0;
        List<IssuedFacultyActivation> activations = new ArrayList<>();

        for (FacultyRowDto row : batch.rows()) {
            if (!row.valid()) continue;

            FacultyId fid = new FacultyId(row.facultyId());
            EmailAddress ea = new EmailAddress(row.email());
            if (teacherRepository.existsByFacultyId(fid) || teacherRepository.existsByEmail(ea)
                    || userRepository.existsByLoginIdentifier(row.facultyId())) {
                duplicates++;
                continue;
            }

            DepartmentEntity dept = departmentRepository.findByCode(new DepartmentCode(row.departmentCode()))
                    .orElse(null);
            if (dept == null) {
                failed++;
                continue;
            }

            TeacherEntity teacher = teacherRepository.save(new TeacherEntity(
                    UUID.randomUUID(),
                    fid,
                    row.firstName(),
                    row.lastName(),
                    ea,
                    row.mobileNumber(),
                    dept,
                    row.designation(),
                    TeacherStatus.ACTIVE
            ));

            // Never assign a common default password — generate random unguessable placeholder until activation
            UserEntity user = userRepository.save(new UserEntity(
                    UUID.randomUUID(),
                    row.facultyId(),
                    passwordEncoder.encode(UUID.randomUUID().toString() + "!" + UUID.randomUUID()),
                    AccountStatus.PENDING_ACTIVATION,
                    true,
                    null,
                    teacher.getId(),
                    Set.of(teacherRole)
            ));

            String rawToken = authService.issueActivationToken(user, adminIdentifier);
            activations.add(new IssuedFacultyActivation(row.facultyId(), exposeDevTokens ? rawToken : null));
            success++;
        }

        auditService.record(adminIdentifier, batchId, "FACULTY_BULK_IMPORT", "SUCCESS",
                "Registered=" + success + ", Duplicates=" + duplicates + ", Invalid=" + batch.invalidRecords());

        return new FacultyImportResult(
                batchId, batch.rows().size(), success, duplicates, batch.invalidRecords(), failed, activations
        );
    }

    public byte[] exportFacultyErrorReportCsv(UUID batchId) {
        FacultyBatch batch = facultyBatches.get(batchId);
        if (batch == null) {
            throw new IllegalStateException("Import preview batch not found or expired.");
        }
        StringBuilder sb = new StringBuilder("row_number,faculty_id,email,status,error_message\n");
        for (FacultyRowDto r : batch.rows()) {
            if (!r.valid()) {
                sb.append(r.rowNumber()).append(',')
                        .append(csvEscape(r.facultyId())).append(',')
                        .append(csvEscape(r.email())).append(',')
                        .append(csvEscape(r.status())).append(',')
                        .append(csvEscape(r.errorMessage())).append('\n');
            }
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public AssignmentPreviewSummary previewAssignmentUpload(MultipartFile file, UUID adminUserId, String adminIdentifier) {
        purgeExpired();
        validateUploadFile(file);
        List<Map<String, String>> rawRows = parseSpreadsheetOrCsv(file);

        Set<String> seenKeys = new HashSet<>();
        List<AssignmentRowDto> evaluated = new ArrayList<>();
        int valid = 0;
        int duplicates = 0;
        int invalid = 0;

        for (int i = 0; i < rawRows.size(); i++) {
            Map<String, String> r = rawRows.get(i);
            int rowNum = i + 2;
            String facultyId = getAny(r, "faculty_id", "facultyid").toUpperCase(Locale.ROOT);
            String subjectCode = getAny(r, "subject_code", "subjectcode", "subject").toUpperCase(Locale.ROOT);
            String academicYear = getAny(r, "academic_year", "academicyear", "year");
            String deptCode = getAny(r, "department_code", "department", "dept").toUpperCase(Locale.ROOT);
            String semStr = getAny(r, "semester", "semester_number");
            String sectionName = getAny(r, "section", "section_name").toUpperCase(Locale.ROOT);

            List<String> errs = new ArrayList<>();
            boolean isDuplicate = false;

            if (facultyId.isBlank()) errs.add("Faculty ID is required");
            if (subjectCode.isBlank()) errs.add("Subject code is required");
            if (academicYear.isBlank()) errs.add("Academic year is required");
            if (deptCode.isBlank()) errs.add("Department code is required");
            if (semStr.isBlank()) errs.add("Semester is required");
            if (sectionName.isBlank()) errs.add("Section is required");

            Integer semesterNum = null;
            if (!semStr.isBlank()) {
                try {
                    semesterNum = Integer.parseInt(semStr.trim());
                } catch (NumberFormatException ex) {
                    errs.add("Invalid semester number: " + semStr);
                }
            }

            TeacherEntity teacher = null;
            if (!facultyId.isBlank()) {
                try {
                    teacher = teacherRepository.findByFacultyId(new FacultyId(facultyId)).orElse(null);
                    if (teacher == null) errs.add("Unknown Faculty ID: " + facultyId);
                } catch (IllegalArgumentException ex) {
                    errs.add("Invalid Faculty ID: " + facultyId);
                }
            }

            SubjectEntity subject = null;
            if (!subjectCode.isBlank()) {
                try {
                    subject = subjectRepository.findByCode(new SubjectCode(subjectCode)).orElse(null);
                    if (subject == null) errs.add("Unknown Subject code: " + subjectCode);
                } catch (IllegalArgumentException ex) {
                    errs.add("Invalid Subject code: " + subjectCode);
                }
            }

            AcademicYearEntity year = academicYear.isBlank() ? null : academicYearRepository.findByYearLabel(academicYear).orElse(null);
            if (!academicYear.isBlank() && year == null) {
                errs.add("Unknown Academic Year: " + academicYear);
            }

            SectionEntity section = null;
            if (!deptCode.isBlank() && year != null && semesterNum != null && !sectionName.isBlank()) {
                DepartmentEntity dept = null;
                try {
                    dept = departmentRepository.findByCode(new DepartmentCode(deptCode)).orElse(null);
                } catch (IllegalArgumentException ignored) {
                }
                if (dept == null) {
                    errs.add("Unknown Department code: " + deptCode);
                } else {
                    final UUID deptId = dept.getId();
                    final UUID yearId = year.getId();
                    final int targetSem = semesterNum;
                    section = sectionRepository.findAll().stream()
                            .filter(s -> s.getDepartment().getId().equals(deptId)
                                    && s.getSemester().getAcademicYear().getId().equals(yearId)
                                    && s.getSemester().getSemesterNumber() == targetSem
                                    && s.getSectionName().equalsIgnoreCase(sectionName))
                            .findFirst()
                            .orElse(null);
                    if (section == null) {
                        errs.add("Section not found: " + deptCode + " " + academicYear + " Sem " + targetSem + " " + sectionName);
                    }
                }
            }

            if (teacher != null && subject != null && section != null && year != null) {
                String dedupKey = teacher.getId() + ":" + subject.getId() + ":" + section.getId() + ":" + year.getId();
                if (!seenKeys.add(dedupKey)) {
                    errs.add("Duplicate assignment in file");
                    isDuplicate = true;
                } else if (assignmentRepository.existsByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId(
                        teacher.getId(), subject.getId(), section.getId(), year.getId())) {
                    errs.add("Assignment already exists in database");
                    isDuplicate = true;
                }
            }

            boolean rowValid = errs.isEmpty();
            String status = rowValid ? "VALID" : (isDuplicate ? "DUPLICATE" : "INVALID");
            if (rowValid) valid++;
            else if (isDuplicate) duplicates++;
            else invalid++;

            evaluated.add(new AssignmentRowDto(
                    rowNum, facultyId, subjectCode, academicYear, deptCode,
                    semesterNum, sectionName, status, rowValid, String.join("; ", errs)
            ));
        }

        UUID batchId = UUID.randomUUID();
        assignmentBatches.put(batchId, new AssignmentBatch(
                batchId, adminUserId, file.getOriginalFilename(),
                clock.instant().plus(BATCH_TTL), evaluated, duplicates, invalid
        ));
        auditService.record(adminIdentifier, batchId, "ASSIGNMENT_BULK_PREVIEW", "SUCCESS",
                "Rows=" + evaluated.size() + ", Valid=" + valid + ", Dup=" + duplicates + ", Invalid=" + invalid);

        return new AssignmentPreviewSummary(
                batchId, file.getOriginalFilename(), evaluated.size(), valid, duplicates, invalid, evaluated
        );
    }

    @Transactional
    public AssignmentImportResult confirmAssignmentImport(UUID batchId, UUID adminUserId, String adminIdentifier) {
        AssignmentBatch batch = assignmentBatches.remove(batchId);
        if (batch == null || batch.expiresAt().isBefore(clock.instant())) {
            throw new IllegalStateException("Assignment preview batch not found or expired. Upload the file again.");
        }
        if (!batch.adminUserId().equals(adminUserId)) {
            throw new SecurityException("You are not authorized to confirm this import batch.");
        }

        int success = 0;
        int duplicates = batch.duplicateRecords();
        int failed = 0;

        for (AssignmentRowDto row : batch.rows()) {
            if (!row.valid()) continue;

            TeacherEntity teacher = teacherRepository.findByFacultyId(new FacultyId(row.facultyId())).orElse(null);
            SubjectEntity subject = subjectRepository.findByCode(new SubjectCode(row.subjectCode())).orElse(null);
            AcademicYearEntity year = academicYearRepository.findByYearLabel(row.academicYear()).orElse(null);
            DepartmentEntity dept = departmentRepository.findByCode(new DepartmentCode(row.departmentCode())).orElse(null);
            if (teacher == null || subject == null || year == null || dept == null || row.semesterNumber() == null) {
                failed++;
                continue;
            }
            final UUID deptId = dept.getId();
            final UUID yearId = year.getId();
            final int targetSem = row.semesterNumber();
            SectionEntity section = sectionRepository.findAll().stream()
                    .filter(s -> s.getDepartment().getId().equals(deptId)
                            && s.getSemester().getAcademicYear().getId().equals(yearId)
                            && s.getSemester().getSemesterNumber() == targetSem
                            && s.getSectionName().equalsIgnoreCase(row.sectionName()))
                    .findFirst()
                    .orElse(null);
            if (section == null) {
                failed++;
                continue;
            }

            if (assignmentRepository.existsByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId(
                    teacher.getId(), subject.getId(), section.getId(), year.getId())) {
                duplicates++;
                continue;
            }

            assignmentRepository.save(new FacultyAssignmentEntity(
                    UUID.randomUUID(),
                    teacher,
                    subject,
                    dept,
                    section,
                    year,
                    LocalDate.now(clock),
                    null,
                    true
            ));
            success++;
        }

        auditService.record(adminIdentifier, batchId, "ASSIGNMENT_BULK_IMPORT", "SUCCESS",
                "Assigned=" + success + ", Duplicates=" + duplicates + ", Invalid=" + batch.invalidRecords());

        return new AssignmentImportResult(
                batchId, batch.rows().size(), success, duplicates, batch.invalidRecords(), failed
        );
    }

    public byte[] exportAssignmentErrorReportCsv(UUID batchId) {
        AssignmentBatch batch = assignmentBatches.get(batchId);
        if (batch == null) {
            throw new IllegalStateException("Import preview batch not found or expired.");
        }
        StringBuilder sb = new StringBuilder("row_number,faculty_id,subject_code,status,error_message\n");
        for (AssignmentRowDto r : batch.rows()) {
            if (!r.valid()) {
                sb.append(r.rowNumber()).append(',')
                        .append(csvEscape(r.facultyId())).append(',')
                        .append(csvEscape(r.subjectCode())).append(',')
                        .append(csvEscape(r.status())).append(',')
                        .append(csvEscape(r.errorMessage())).append('\n');
            }
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void validateUploadFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("File exceeds maximum allowed size of 5 MB.");
        }
        String name = (file.getOriginalFilename() == null ? "" : file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        if (!name.endsWith(".csv") && !name.endsWith(".xlsx")) {
            throw new IllegalArgumentException("Only .csv and .xlsx files are supported.");
        }
    }

    private List<Map<String, String>> parseSpreadsheetOrCsv(MultipartFile file) {
        String name = (file.getOriginalFilename() == null ? "" : file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        List<Map<String, String>> rows = new ArrayList<>();
        try {
            if (name.endsWith(".csv")) {
                try (CSVParser parser = CSVFormat.DEFAULT.builder()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .setIgnoreHeaderCase(true)
                        .setTrim(true)
                        .build()
                        .parse(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
                    for (CSVRecord rec : parser) {
                        if (rows.size() >= MAX_ROWS) {
                            throw new IllegalArgumentException("Maximum " + MAX_ROWS + " rows allowed per upload.");
                        }
                        Map<String, String> map = new java.util.LinkedHashMap<>();
                        rec.toMap().forEach((k, v) -> map.put(normalizeHeader(k), v == null ? "" : v.trim()));
                        rows.add(map);
                    }
                }
            } else {
                try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
                    Sheet sheet = wb.getSheetAt(0);
                    DataFormatter formatter = new DataFormatter();
                    Row headerRow = sheet.getRow(0);
                    if (headerRow == null) {
                        throw new IllegalArgumentException("Excel file has no header row.");
                    }
                    List<String> headers = new ArrayList<>();
                    for (int c = 0; c < headerRow.getLastCellNum(); c++) {
                        headers.add(normalizeHeader(formatter.formatCellValue(headerRow.getCell(c))));
                    }
                    for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                        Row row = sheet.getRow(r);
                        if (row == null) continue;
                        if (rows.size() >= MAX_ROWS) {
                            throw new IllegalArgumentException("Maximum " + MAX_ROWS + " rows allowed per upload.");
                        }
                        Map<String, String> map = new java.util.LinkedHashMap<>();
                        boolean anyNonBlank = false;
                        for (int c = 0; c < headers.size(); c++) {
                            String val = formatter.formatCellValue(row.getCell(c)).trim();
                            if (!val.isBlank()) anyNonBlank = true;
                            map.put(headers.get(c), val);
                        }
                        if (anyNonBlank) rows.add(map);
                    }
                }
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to read uploaded file: " + ex.getMessage());
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file contains no data rows.");
        }
        return rows;
    }

    private byte[] buildTemplateBytes(String sheetName, String[] headers, List<String[]> sampleRows, String format) {
        if ("xlsx".equalsIgnoreCase(format)) {
            try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                Sheet sheet = wb.createSheet(sheetName);
                Row h = sheet.createRow(0);
                for (int c = 0; c < headers.length; c++) {
                    h.createCell(c).setCellValue(headers[c]);
                }
                for (int r = 0; r < sampleRows.size(); r++) {
                    Row row = sheet.createRow(r + 1);
                    String[] vals = sampleRows.get(r);
                    for (int c = 0; c < vals.length; c++) {
                        row.createCell(c).setCellValue(vals[c]);
                    }
                }
                wb.write(out);
                return out.toByteArray();
            } catch (IOException ex) {
                throw new IllegalStateException("Failed to generate Excel template", ex);
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", headers)).append('\n');
        for (String[] row : sampleRows) {
            for (int i = 0; i < row.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(csvEscape(row[i]));
            }
            sb.append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String normalizeHeader(String h) {
        return h == null ? "" : h.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s\\-]+", "_");
    }

    private String getAny(Map<String, String> row, String... keys) {
        for (String k : keys) {
            String val = row.get(k);
            if (val != null && !val.isBlank()) return val.trim();
        }
        return "";
    }

    private String csvEscape(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")
                ? "\"" + escaped + "\""
                : escaped;
    }

    private void purgeExpired() {
        Instant now = clock.instant();
        facultyBatches.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now));
        assignmentBatches.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now));
    }
}
