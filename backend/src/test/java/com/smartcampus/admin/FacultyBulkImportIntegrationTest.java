package com.smartcampus.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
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
import com.smartcampus.common.domain.AcademicPeriod;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.SubjectType;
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
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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
class FacultyBulkImportIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private DepartmentJpaRepository departmentRepository;
    @Autowired private AcademicYearJpaRepository yearRepository;
    @Autowired private SemesterJpaRepository semesterRepository;
    @Autowired private SectionJpaRepository sectionRepository;
    @Autowired private SubjectJpaRepository subjectRepository;
    @Autowired private TeacherJpaRepository teacherRepository;
    @Autowired private FacultyAssignmentJpaRepository assignmentRepository;

    private SmartCampusUserDetails adminPrincipal() {
        RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN).orElseThrow();
        UserEntity admin = userRepository.findByLoginIdentifier("BULKFACADMIN01").orElseGet(() ->
                userRepository.save(new UserEntity(
                        UUID.randomUUID(),
                        "BULKFACADMIN01",
                        passwordEncoder.encode("AdminPass#2026!"),
                        AccountStatus.ACTIVE,
                        false,
                        null,
                        null,
                        Set.of(adminRole)
                )));
        return new SmartCampusUserDetails(admin);
    }

    @Test
    void supportsTemplatesPreviewValidationCommitErrorReportAndAssignmentImport() throws Exception {
        SmartCampusUserDetails admin = adminPrincipal();

        DepartmentEntity dept = departmentRepository.findByCode(new DepartmentCode("CSE"))
                .orElseGet(() -> departmentRepository.save(
                        new DepartmentEntity(UUID.randomUUID(), new DepartmentCode("CSE"), "Computer Science", true)));

        String yearLabel = "2027-28";
        AcademicPeriodEmbeddable termPeriod = new AcademicPeriodEmbeddable(
                new AcademicPeriod(LocalDate.of(2027, 8, 1), LocalDate.of(2028, 5, 31)));
        AcademicYearEntity year = yearRepository.findByYearLabel(yearLabel).orElseGet(() ->
                yearRepository.save(new AcademicYearEntity(UUID.randomUUID(), yearLabel, termPeriod, true)));
        SemesterEntity sem = semesterRepository.findByAcademicYearIdAndSemesterNumber(year.getId(), (short) 3)
                .orElseGet(() -> semesterRepository.save(new SemesterEntity(UUID.randomUUID(), year, (short) 3, termPeriod, true)));
        SectionEntity sec = sectionRepository.findByDepartmentIdAndSemesterId(dept.getId(), sem.getId()).stream()
                .filter(s -> "A".equalsIgnoreCase(s.getSectionName()))
                .findFirst()
                .orElseGet(() -> sectionRepository.save(new SectionEntity(UUID.randomUUID(), dept, sem, "A", true)));
        SubjectEntity subj = subjectRepository.findByCode(new SubjectCode("1BCS901"))
                .orElseGet(() -> subjectRepository.save(new SubjectEntity(
                        UUID.randomUUID(), new SubjectCode("1BCS901"), "Advanced Java", (short) 4, SubjectType.THEORY, true)));

        // 1. Templates (CSV and XLSX)
        mockMvc.perform(get("/api/v1/admin/teachers/import/template?format=csv").with(user(admin)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/teachers/import/template?format=xlsx").with(user(admin)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/faculty-assignments/import/template?format=csv").with(user(admin)))
                .andExpect(status().isOk());

        // 2. Preview CSV with 2 valid rows, 1 duplicate row, 1 invalid department row
        String csv = """
                faculty_id,first_name,last_name,email,mobile_number,department_code,designation,joining_date
                FAC951,Aarav,Menon,aarav.menon@smartcampus.edu,+919845000951,CSE,Professor,2024-08-01
                FAC952,Meera,Nair,meera.nair@smartcampus.edu,+919845000952,CSE,Assistant Professor,2025-01-15
                FAC951,Dup,Row,dup.row@smartcampus.edu,+919845000953,CSE,Lecturer,2025-01-15
                FAC953,Bad,Dept,bad.dept@smartcampus.edu,+919845000954,NOPE,Lecturer,2025-01-15
                """;
        MockMultipartFile file = new MockMultipartFile("file", "faculty.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        MvcResult previewRes = mockMvc.perform(multipart("/api/v1/admin/teachers/import/preview")
                        .file(file).with(user(admin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRecords").value(4))
                .andExpect(jsonPath("$.data.validRecords").value(2))
                .andExpect(jsonPath("$.data.duplicateRecords").value(1))
                .andExpect(jsonPath("$.data.invalidRecords").value(1))
                .andReturn();

        String batchId = objectMapper.readTree(previewRes.getResponse().getContentAsString())
                .path("data").path("batchId").asText();

        // 3. Error report CSV download
        MvcResult errRes = mockMvc.perform(get("/api/v1/admin/teachers/import/" + batchId + "/errors.csv").with(user(admin)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(errRes.getResponse().getContentAsString()).contains("FAC953").contains("Unknown department code");

        // 4. Confirm faculty import -> creates PENDING_ACTIVATION accounts + activation tokens
        mockMvc.perform(post("/api/v1/admin/teachers/import/" + batchId + "/confirm")
                        .with(user(admin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.successfulRegistrations").value(2))
                .andExpect(jsonPath("$.data.activations.length()").value(2));

        assertThat(teacherRepository.existsByFacultyId(new FacultyId("FAC951"))).isTrue();
        UserEntity facUser = userRepository.findByLoginIdentifier("FAC951").orElseThrow();
        assertThat(facUser.getAccountStatus()).isEqualTo(AccountStatus.PENDING_ACTIVATION);
        assertThat(facUser.isMustChangePassword()).isTrue();

        // 5. Bulk faculty-subject assignment import
        String assignCsv = """
                faculty_id,subject_code,academic_year,department_code,semester,section
                FAC951,1BCS901,2027-28,CSE,3,A
                FAC952,1BCS901,2027-28,CSE,3,A
                FAC951,1BCS901,2027-28,CSE,3,A
                """;
        MockMultipartFile assignFile = new MockMultipartFile("file", "assign.csv", "text/csv", assignCsv.getBytes(StandardCharsets.UTF_8));
        MvcResult assignPreview = mockMvc.perform(multipart("/api/v1/admin/faculty-assignments/import/preview")
                        .file(assignFile).with(user(admin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.validRecords").value(2))
                .andExpect(jsonPath("$.data.duplicateRecords").value(1))
                .andReturn();

        JsonNode assignJson = objectMapper.readTree(assignPreview.getResponse().getContentAsString());
        String assignBatchId = assignJson.path("data").path("batchId").asText();

        mockMvc.perform(post("/api/v1/admin/faculty-assignments/import/" + assignBatchId + "/confirm")
                        .with(user(admin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.successfulRegistrations").value(2));

        var t951 = teacherRepository.findByFacultyId(new FacultyId("FAC951")).orElseThrow();
        assertThat(assignmentRepository.existsByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId(
                t951.getId(), subj.getId(), sec.getId(), year.getId())).isTrue();
    }
}
