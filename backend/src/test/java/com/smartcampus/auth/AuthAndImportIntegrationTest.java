package com.smartcampus.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.auth.service.AuthService;
import com.smartcampus.common.domain.AcademicPeriod;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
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
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AuthAndImportIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private StudentJpaRepository studentRepository;
    @Autowired private TeacherJpaRepository teacherRepository;
    @Autowired private DepartmentJpaRepository departmentRepository;
    @Autowired private AcademicYearJpaRepository yearRepository;
    @Autowired private SemesterJpaRepository semesterRepository;
    @Autowired private SectionJpaRepository sectionRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthService authService;

    private UUID adminUserId;
    private UUID student1Id;
    private UUID student2Id;

    @BeforeEach
    void setupAcademicStructure() {
        if (departmentRepository.findByCode(new DepartmentCode("CSE")).isEmpty()) {
            DepartmentEntity cse = departmentRepository.save(
                    new DepartmentEntity(UUID.randomUUID(), new DepartmentCode("CSE"), "Computer Science", true));
            AcademicYearEntity year = yearRepository.save(new AcademicYearEntity(
                    UUID.randomUUID(), "2026-27",
                    new AcademicPeriodEmbeddable(new AcademicPeriod(
                            LocalDate.of(2026, 8, 1), LocalDate.of(2027, 5, 31))), true));
            SemesterEntity sem3 = semesterRepository.save(new SemesterEntity(
                    UUID.randomUUID(), year, (short) 3,
                    new AcademicPeriodEmbeddable(new AcademicPeriod(
                            LocalDate.of(2026, 8, 1), LocalDate.of(2026, 12, 31))), true));
            sectionRepository.save(new SectionEntity(UUID.randomUUID(), cse, sem3, "A", true));
        }

        if (!userRepository.existsByLoginIdentifier("ADMIN01")) {
            RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN).orElseThrow();
            UserEntity admin = userRepository.save(new UserEntity(
                    UUID.randomUUID(), "ADMIN01", passwordEncoder.encode("StrongAdminPass123!"),
                    AccountStatus.ACTIVE, false, null, null, Set.of(adminRole)));
            adminUserId = admin.getId();
        } else {
            adminUserId = userRepository.findByLoginIdentifier("ADMIN01").orElseThrow().getId();
        }

        if (!userRepository.existsByLoginIdentifier("1XX26CS001")) {
            RoleEntity studentRole = roleRepository.findByName(UserRole.STUDENT).orElseThrow();
            StudentEntity s1 = studentRepository.save(new StudentEntity(
                    UUID.randomUUID(), new StudentUsn("1XX26CS001"), "Rahul", "Kumar",
                    LocalDate.of(2007, 8, 15), new EmailAddress("rahul.test@example.edu"),
                    "+919000000001", StudentStatus.ACTIVE));
            student1Id = s1.getId();
            userRepository.save(new UserEntity(
                    UUID.randomUUID(), "1XX26CS001", passwordEncoder.encode("StudentPass123!"),
                    AccountStatus.ACTIVE, false, s1.getId(), null, Set.of(studentRole)));

            StudentEntity s2 = studentRepository.save(new StudentEntity(
                    UUID.randomUUID(), new StudentUsn("1XX26CS002"), "Ananya", "Sharma",
                    LocalDate.of(2007, 4, 22), new EmailAddress("ananya.test@example.edu"),
                    "+919000000002", StudentStatus.ACTIVE));
            student2Id = s2.getId();
            userRepository.save(new UserEntity(
                    UUID.randomUUID(), "1XX26CS002", passwordEncoder.encode("StudentPass123!"),
                    AccountStatus.ACTIVE, false, s2.getId(), null, Set.of(studentRole)));
        } else {
            student1Id = studentRepository.findByUsn(new StudentUsn("1XX26CS001")).orElseThrow().getId();
            student2Id = studentRepository.findByUsn(new StudentUsn("1XX26CS002")).orElseThrow().getId();
        }

        if (!userRepository.existsByLoginIdentifier("FAC104")) {
            DepartmentEntity cse = departmentRepository.findByCode(new DepartmentCode("CSE")).orElseThrow();
            RoleEntity teacherRole = roleRepository.findByName(UserRole.TEACHER).orElseThrow();
            TeacherEntity t = teacherRepository.save(new TeacherEntity(
                    UUID.randomUUID(), new FacultyId("FAC104"), "Suresh", "Kumar",
                    new EmailAddress("fac104@example.edu"), "+919000000020",
                    cse, "Associate Professor", TeacherStatus.ACTIVE));
            userRepository.save(new UserEntity(
                    UUID.randomUUID(), "FAC104", passwordEncoder.encode("TeacherPass123!"),
                    AccountStatus.ACTIVE, false, null, t.getId(), Set.of(teacherRole)));
        }
    }

    private MockHttpSession loginAs(String identifier, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void enforcesRoleAndObjectLevelAuthorizationAndCsrf() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());

        // Missing CSRF on POST -> 403
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"1XX26CS001\",\"password\":\"StudentPass123!\"}"))
                .andExpect(status().isForbidden());

        // Student login (case-insensitive normalized USN)
        MockHttpSession studentSession = loginAs(" 1xx26cs001 ", "StudentPass123!");
        mockMvc.perform(get("/api/v1/students/me").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.usn").value("1XX26CS001"));

        // Object-level authorization: student cannot read another student's profile -> 403
        mockMvc.perform(get("/api/v1/students/" + student2Id).session(studentSession))
                .andExpect(status().isForbidden());

        // Student cannot access admin endpoints -> 403
        mockMvc.perform(get("/api/v1/admin/accounts/students").session(studentSession))
                .andExpect(status().isForbidden());

        // Teacher login & isolation
        MockHttpSession teacherSession = loginAs("FAC104", "TeacherPass123!");
        mockMvc.perform(get("/api/v1/teachers/me").session(teacherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.facultyId").value("FAC104"));
        mockMvc.perform(get("/api/v1/admin/accounts/students").session(teacherSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void supportsActivationTokenLifecycleAndPasswordReset() throws Exception {
        RoleEntity studentRole = roleRepository.findByName(UserRole.STUDENT).orElseThrow();
        StudentEntity pendingStudent = studentRepository.save(new StudentEntity(
                UUID.randomUUID(), new StudentUsn("1XX26CS050"), "Pending", "User",
                LocalDate.of(2007, 6, 10), new EmailAddress("pending50@example.edu"),
                "+919000000050", StudentStatus.ACTIVE));
        UserEntity pendingUser = userRepository.save(new UserEntity(
                UUID.randomUUID(), "1XX26CS050", "!PENDING!LOCKED",
                AccountStatus.PENDING_ACTIVATION, true, pendingStudent.getId(), null, Set.of(studentRole)));

        String rawToken = authService.issueActivationToken(pendingUser, "ADMIN01");

        // Pending account cannot login before activation
        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"1XX26CS050\",\"password\":\"SomePass123!\"}"))
                .andExpect(status().isUnauthorized());

        // Activate account
        mockMvc.perform(post("/api/v1/auth/activate")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"1XX26CS050\",\"token\":\"" + rawToken + "\",\"newPassword\":\"MyPermPass123!\"}"))
                .andExpect(status().isOk());

        // Token reuse rejected
        mockMvc.perform(post("/api/v1/auth/activate")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"1XX26CS050\",\"token\":\"" + rawToken + "\",\"newPassword\":\"MyPermPass123!\"}"))
                .andExpect(status().isBadRequest());

        // Activated account can log in
        loginAs("1XX26CS050", "MyPermPass123!");

        // Password reset flow
        String resetToken = authService.requestPasswordReset("1XX26CS050");
        assertThat(resetToken).isNotBlank();
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + resetToken + "\",\"newPassword\":\"ResetPass456!\"}"))
                .andExpect(status().isOk());
        loginAs("1XX26CS050", "ResetPass456!");
    }

    @Test
    void supportsCsvAndExcelBulkImportPreviewConfirmAnd2000RowBenchmark() throws Exception {
        MockHttpSession adminSession = loginAs("ADMIN01", "StrongAdminPass123!");

        // 1. Invalid CSV (duplicate USN + bad DOB) -> preview shows errors, confirm blocked
        String badCsv = """
                usn,first_name,last_name,date_of_birth,department_code,academic_year,semester,section,student_email,student_mobile,parent_name,parent_mobile,parent_relationship,parent_messaging_consent
                1XX26CS001,Dup,User,2007-08-15,CSE,2026-27,3,A,dup@example.edu,+919000000101,,,,
                1XX26CS199,Bad,Date,2099-01-01,CSE,2026-27,3,A,bad@example.edu,+919000000102,,,,
                """;
        MockMultipartFile badFile = new MockMultipartFile("file", "bad.csv", "text/csv", badCsv.getBytes(StandardCharsets.UTF_8));
        MvcResult badRes = mockMvc.perform(multipart("/api/v1/admin/students/import/preview")
                        .file(badFile)
                        .session(adminSession)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.invalidRows").value(2))
                .andReturn();
        String badBatchId = objectMapper.readTree(badRes.getResponse().getContentAsString())
                .path("data").path("batchId").asText();

        mockMvc.perform(post("/api/v1/admin/students/import/" + badBatchId + "/confirm")
                        .session(adminSession).with(csrf()))
                .andExpect(status().isBadRequest());

        // 2. Valid Excel (.xlsx) import
        byte[] xlsxBytes;
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet s = wb.createSheet("Students");
            Row h = s.createRow(0);
            String[] cols = {"usn","first_name","last_name","date_of_birth","department_code","academic_year","semester","section","student_email","student_mobile"};
            for (int i = 0; i < cols.length; i++) h.createCell(i).setCellValue(cols[i]);
            Row r = s.createRow(1);
            String[] vals = {"1XX26CS300","Excel","Student","2007-05-12","CSE","2026-27","3","A","excel300@example.edu","+919000000300"};
            for (int i = 0; i < vals.length; i++) r.createCell(i).setCellValue(vals[i]);
            wb.write(out);
            xlsxBytes = out.toByteArray();
        }
        MockMultipartFile xlsxFile = new MockMultipartFile(
                "file", "students.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsxBytes);
        MvcResult xlsxRes = mockMvc.perform(multipart("/api/v1/admin/students/import/preview")
                        .file(xlsxFile).session(adminSession).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.validRows").value(1))
                .andReturn();
        String xlsxBatchId = objectMapper.readTree(xlsxRes.getResponse().getContentAsString())
                .path("data").path("batchId").asText();

        mockMvc.perform(post("/api/v1/admin/students/import/" + xlsxBatchId + "/confirm")
                        .session(adminSession).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.importedCount").value(1));

        // Repeated confirmation rejected -> 409 Conflict
        mockMvc.perform(post("/api/v1/admin/students/import/" + xlsxBatchId + "/confirm")
                        .session(adminSession).with(csrf()))
                .andExpect(status().isConflict());

        // 3. 2,000-row synthetic CSV import benchmark
        StringBuilder bigCsv = new StringBuilder(
                "usn,first_name,last_name,date_of_birth,department_code,academic_year,semester,section,student_email,student_mobile\n");
        for (int i = 1; i <= 2000; i++) {
            String usn = String.format("1XX26IT%04d", i);
            bigCsv.append(usn).append(",Student,N").append(i)
                  .append(",2007-08-15,CSE,2026-27,3,A,")
                  .append(usn.toLowerCase()).append("@example.edu,+9191000").append(String.format("%05d", i))
                  .append('\n');
        }
        MockMultipartFile bigFile = new MockMultipartFile(
                "file", "bulk2000.csv", "text/csv", bigCsv.toString().getBytes(StandardCharsets.UTF_8));
        MvcResult bigPreview = mockMvc.perform(multipart("/api/v1/admin/students/import/preview")
                        .file(bigFile).session(adminSession).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRows").value(2000))
                .andExpect(jsonPath("$.data.validRows").value(2000))
                .andReturn();
        JsonNode bigNode = objectMapper.readTree(bigPreview.getResponse().getContentAsString());
        String bigBatchId = bigNode.path("data").path("batchId").asText();

        mockMvc.perform(post("/api/v1/admin/students/import/" + bigBatchId + "/confirm")
                        .session(adminSession).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.importedCount").value(2000));
    }
}
