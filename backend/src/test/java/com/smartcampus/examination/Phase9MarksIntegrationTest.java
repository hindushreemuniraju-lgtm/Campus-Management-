package com.smartcampus.examination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.UserRole;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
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
class Phase9MarksIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String adminId;

    @BeforeEach
    void setupAdmin() {
        adminId = "ADM9_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN)
                .orElseGet(() -> roleRepository.save(new RoleEntity(UUID.randomUUID(), UserRole.ADMIN)));
        userRepository.save(new UserEntity(
                UUID.randomUUID(), adminId, passwordEncoder.encode("StrongAdminPass!2026"),
                AccountStatus.ACTIVE, false, null, null, Set.of(adminRole)
        ));
    }

    private MockHttpSession login(String id, String pw) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + id + "\",\"password\":\"" + pw + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    @Test
    void fullAssessmentPolicyGradebookImportPublishAndSecurityLifecycle() throws Exception {
        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        LocalDate today = LocalDate.now();
        String deptCode = "MK" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"Marks Dept\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"Y9-" + UUID.randomUUID().toString().substring(0, 5) + "\",\"startDate\":\"" + today.minusDays(30) + "\",\"endDate\":\"" + today.plusDays(90) + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"" + today.minusDays(30) + "\",\"endDate\":\"" + today.plusDays(90) + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String subId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"MK" + UUID.randomUUID().toString().substring(0, 4).toUpperCase() + "\",\"name\":\"Algorithms\",\"credits\":4,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String fac1 = "FMK1" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String teacher1Res = mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + fac1 + "\",\"firstName\":\"Dr\",\"lastName\":\"Rao\",\"email\":\"" + fac1.toLowerCase() + "@smartcampus.edu\",\"mobileNumber\":\"+919876500111\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Professor\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String teacher1Id = objectMapper.readTree(teacher1Res).path("data").path("teacherId").asText();
        String tok1 = objectMapper.readTree(teacher1Res).path("data").path("devActivationToken").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + fac1 + "\",\"token\":\"" + tok1 + "\",\"newPassword\":\"TeacherPass!2026\"}")).andExpect(status().isOk());

        String fac2 = "FMK2" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String teacher2Res = mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + fac2 + "\",\"firstName\":\"Prof\",\"lastName\":\"Nair\",\"email\":\"" + fac2.toLowerCase() + "@smartcampus.edu\",\"mobileNumber\":\"+919876500112\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Lecturer\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String tok2 = objectMapper.readTree(teacher2Res).path("data").path("devActivationToken").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + fac2 + "\",\"token\":\"" + tok2 + "\",\"newPassword\":\"TeacherPass!2026\"}")).andExpect(status().isOk());

        String faId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + teacher1Id + "\",\"subjectId\":\"" + subId + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"" + today.minusDays(15) + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String usn1 = "1MK26CS001";
        String usn2 = "1MK26CS002";
        String st1Res = mockMvc.perform(post("/api/v1/admin/students")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usn1 + "\",\"firstName\":\"Asha\",\"lastName\":\"Rao\",\"dateOfBirth\":\"2005-03-10\",\"email\":\"asha.m9@smartcampus.edu\",\"mobileNumber\":\"+919876501111\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String st1Id = objectMapper.readTree(st1Res).path("data").path("studentId").asText();
        String st1Tok = objectMapper.readTree(st1Res).path("data").path("devActivationToken").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + usn1 + "\",\"token\":\"" + st1Tok + "\",\"newPassword\":\"StudentPass!2026\"}")).andExpect(status().isOk());

        String st2Res = mockMvc.perform(post("/api/v1/admin/students")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usn2 + "\",\"firstName\":\"Babu\",\"lastName\":\"K\",\"dateOfBirth\":\"2005-04-12\",\"email\":\"babu.m9@smartcampus.edu\",\"mobileNumber\":\"+919876501112\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String st2Id = objectMapper.readTree(st2Res).path("data").path("studentId").asText();

        // 1. Invalid weighted policy rejected (weights != 100)
        mockMvc.perform(post("/api/v1/admin/assessment-policies")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyName\":\"Bad Weights\",\"schemeCode\":\"VTU_EX\",\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"subjectType\":\"THEORY\",\"calculationStrategy\":\"WEIGHTED_SUM\",\"maxInternalMarks\":50,\"decimalScale\":2,\"absentHandling\":\"TREAT_AS_ZERO_IN_AGGREGATE\",\"effectiveFrom\":\"" + today.minusDays(10) + "\",\"components\":[{\"componentCode\":\"IA1\",\"componentName\":\"IA 1\",\"componentType\":\"INTERNAL_TEST\",\"maxRawMarks\":30,\"weightPercentage\":50,\"requiredComponent\":true,\"displayOrder\":1}]}"))
                .andExpect(status().isBadRequest());

        // 2. Valid policy created & activated
        String polRes = mockMvc.perform(post("/api/v1/admin/assessment-policies")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyName\":\"VTU 2025 Illustrative\",\"schemeCode\":\"VTU_2025_EX\",\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"subjectType\":\"THEORY\",\"calculationStrategy\":\"AVERAGE_OF_COMPONENTS\",\"maxInternalMarks\":50,\"minimumPassMarks\":20,\"decimalScale\":2,\"absentHandling\":\"TREAT_AS_ZERO_IN_AGGREGATE\",\"effectiveFrom\":\"" + today.minusDays(10) + "\",\"components\":[{\"componentCode\":\"IA1\",\"componentName\":\"Internal Assessment 1\",\"componentType\":\"INTERNAL_TEST\",\"maxRawMarks\":30,\"requiredComponent\":true,\"displayOrder\":1}]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode polData = objectMapper.readTree(polRes).path("data");
        String polId = polData.path("id").asText();
        String compId = polData.path("components").get(0).path("id").asText();

        mockMvc.perform(post("/api/v1/admin/assessment-policies/" + polId + "/activate").session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.policyStatus").value("ACTIVE"));

        MockHttpSession teacher1 = login(fac1, "TeacherPass!2026");
        MockHttpSession teacher2 = login(fac2, "TeacherPass!2026");
        MockHttpSession student1 = login(usn1, "StudentPass!2026");

        // 3. Unauthorized teacher cannot create assessment for fac1's assignment
        mockMvc.perform(post("/api/v1/teacher/assessments")
                        .session(teacher2).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyAssignmentId\":\"" + faId + "\",\"componentId\":\"" + compId + "\",\"assessmentTitle\":\"IA 1\",\"assessmentDate\":\"" + today + "\",\"maxMarks\":30}"))
                .andExpect(status().isForbidden());

        // 4. Authorized teacher creates assessment -> historical roster loaded (2 students)
        String assessRes = mockMvc.perform(post("/api/v1/teacher/assessments")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyAssignmentId\":\"" + faId + "\",\"componentId\":\"" + compId + "\",\"assessmentTitle\":\"IA 1\",\"assessmentDate\":\"" + today + "\",\"maxMarks\":30}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.assessment.totalStudents").value(2))
                .andReturn().getResponse().getContentAsString();
        String assessId = objectMapper.readTree(assessRes).path("data").path("assessment").path("id").asText();

        // 5. Validation: negative marks & > maxMarks & ABSENT with numeric marks rejected
        mockMvc.perform(put("/api/v1/teacher/assessments/" + assessId + "/draft")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0,\"marks\":[{\"studentId\":\"" + st1Id + "\",\"resultStatus\":\"SCORED\",\"rawMarks\":-1}]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/teacher/assessments/" + assessId + "/draft")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0,\"marks\":[{\"studentId\":\"" + st1Id + "\",\"resultStatus\":\"SCORED\",\"rawMarks\":31}]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/teacher/assessments/" + assessId + "/draft")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0,\"marks\":[{\"studentId\":\"" + st1Id + "\",\"resultStatus\":\"ABSENT\",\"rawMarks\":10}]}"))
                .andExpect(status().isBadRequest());

        // 6. Save partial draft (st1=24, st2=UNMARKED) -> draft privacy for student1
        mockMvc.perform(put("/api/v1/teacher/assessments/" + assessId + "/draft")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0,\"marks\":[{\"studentId\":\"" + st1Id + "\",\"resultStatus\":\"SCORED\",\"rawMarks\":24}]}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/student/marks/summary").session(student1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPublishedMarks").value(false));

        // 7. Incomplete publication rejected (st2 is UNMARKED)
        mockMvc.perform(post("/api/v1/teacher/assessments/" + assessId + "/publish")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0}"))
                .andExpect(status().isBadRequest());

        // 8. CSV upload: formula injection rejected in preview, valid CSV confirmed atomically
        MockMultipartFile badCsv = new MockMultipartFile(
                "file", "bad.csv", "text/csv",
                ("usn,marks_obtained,result_status,remarks\n" + usn1 + ",=10+20,SCORED,bad\n").getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/v1/teacher/assessments/" + assessId + "/import/preview")
                        .file(badCsv).session(teacher1).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.invalidRows").value(1));

        MockMultipartFile goodCsv = new MockMultipartFile(
                "file", "good.csv", "text/csv",
                ("usn,marks_obtained,result_status,remarks\n" + usn1 + ",27,SCORED,Good\n" + usn2 + ",,ABSENT,Medical\n").getBytes(StandardCharsets.UTF_8));
        String previewRes = mockMvc.perform(multipart("/api/v1/teacher/assessments/" + assessId + "/import/preview")
                        .file(goodCsv).session(teacher1).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.validRows").value(2))
                .andExpect(jsonPath("$.data.invalidRows").value(0))
                .andReturn().getResponse().getContentAsString();
        String batchId = objectMapper.readTree(previewRes).path("data").path("batchId").asText();

        // Teacher2 cannot confirm Teacher1's upload batch
        mockMvc.perform(post("/api/v1/teacher/assessments/" + assessId + "/import/confirm?batchId=" + batchId)
                        .session(teacher2).with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/teacher/assessments/" + assessId + "/import/confirm?batchId=" + batchId)
                        .session(teacher1).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assessment.scoredCount").value(1))
                .andExpect(jsonPath("$.data.assessment.absentCount").value(1));

        // Repeated confirmation rejected
        mockMvc.perform(post("/api/v1/teacher/assessments/" + assessId + "/import/confirm?batchId=" + batchId)
                        .session(teacher1).with(csrf()))
                .andExpect(status().isConflict());

        // 9. Publish atomically -> student1 sees published mark (27/30 = 90%, policy calculated = 45.00/50)
        String pubRes = mockMvc.perform(post("/api/v1/teacher/assessments/" + assessId + "/publish")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assessment.assessmentStatus").value("PUBLISHED"))
                .andReturn().getResponse().getContentAsString();
        String st1MarkId = objectMapper.readTree(pubRes).path("data").path("roster").get(0).path("markId").asText();

        mockMvc.perform(get("/api/v1/student/marks/summary").session(student1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPublishedMarks").value(true))
                .andExpect(jsonPath("$.data.subjects[0].calculatedInternalMarks").value(45.0));

        // 10. Published marks remain read-only by default (amendment-enabled=false -> 409)
        mockMvc.perform(post("/api/v1/teacher/assessments/" + assessId + "/amend")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assessmentMarkId\":\"" + st1MarkId + "\",\"newStatus\":\"SCORED\",\"newMarks\":28,\"reason\":\"Re-evaluation\"}"))
                .andExpect(status().isConflict());

        // 11. Admin oversight & exports + RBAC + CSRF
        mockMvc.perform(get("/api/v1/admin/marks/overview").session(admin)).andExpect(status().isOk());
        MvcResult csvRes = mockMvc.perform(get("/api/v1/admin/marks/reports/export/csv").session(admin))
                .andExpect(status().isOk()).andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains(usn1);

        mockMvc.perform(get("/api/v1/admin/marks/overview").session(student1)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/teacher/assessments").session(teacher1).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }
}
