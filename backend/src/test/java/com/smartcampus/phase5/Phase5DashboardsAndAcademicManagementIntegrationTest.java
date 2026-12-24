package com.smartcampus.phase5;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import com.smartcampus.common.domain.UserRole;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class Phase5DashboardsAndAcademicManagementIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String adminIdentifier;

    @BeforeEach
    void setupAdmin() {
        adminIdentifier = "ADM5_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN)
                .orElseGet(() -> roleRepository.save(new RoleEntity(UUID.randomUUID(), UserRole.ADMIN)));
        UserEntity admin = new UserEntity(
                UUID.randomUUID(),
                adminIdentifier,
                passwordEncoder.encode("StrongAdminPass!2026"),
                AccountStatus.ACTIVE,
                false,
                null,
                null,
                Set.of(adminRole)
        );
        userRepository.save(admin);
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
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/admin/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/teacher/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/student/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void endToEndAcademicMasterDataStudentTeacherAssignmentAndRoleScopedDashboards() throws Exception {
        MockHttpSession adminSession = loginAs(adminIdentifier, "StrongAdminPass!2026");

        // 1. Admin Dashboard baseline
        mockMvc.perform(get("/api/v1/admin/dashboard").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalStudents").isNumber())
                .andExpect(jsonPath("$.data.activeUserAccounts").isNumber());

        // 2. Create Department + Duplicate 409 check
        String deptCode = "CS" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        MvcResult deptRes = mockMvc.perform(post("/api/v1/admin/departments")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"Computer Science\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value(deptCode))
                .andReturn();
        String deptId = objectMapper.readTree(deptRes.getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/admin/departments")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"Duplicate Dept\"}"))
                .andExpect(status().isConflict());

        // 3. Create Academic Year, Semester, Two Sections (Sec A and Sec B), and Subject
        String yearLabel = "2028-" + UUID.randomUUID().toString().substring(0, 2);
        MvcResult yearRes = mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"" + yearLabel + "\",\"startDate\":\"2028-08-01\",\"endDate\":\"2029-05-31\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String yearId = objectMapper.readTree(yearRes.getResponse().getContentAsString()).path("data").path("id").asText();

        MvcResult semRes = mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2028-08-01\",\"endDate\":\"2028-12-20\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String semId = objectMapper.readTree(semRes.getResponse().getContentAsString()).path("data").path("id").asText();

        MvcResult secARes = mockMvc.perform(post("/api/v1/admin/sections")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String secAId = objectMapper.readTree(secARes.getResponse().getContentAsString()).path("data").path("id").asText();

        MvcResult secBRes = mockMvc.perform(post("/api/v1/admin/sections")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"B\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String secBId = objectMapper.readTree(secBRes.getResponse().getContentAsString()).path("data").path("id").asText();

        String subCode = "SUB" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        MvcResult subRes = mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + subCode + "\",\"name\":\"Data Structures\",\"credits\":4,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String subId = objectMapper.readTree(subRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // 4. Register Teacher + Activate
        String facId = "FAC" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        MvcResult teacherRes = mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + facId + "\",\"firstName\":\"Asha\",\"lastName\":\"Rao\",\"email\":\"" + facId.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919876543210\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Associate Professor\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode teacherNode = objectMapper.readTree(teacherRes.getResponse().getContentAsString()).path("data");
        String teacherId = teacherNode.path("teacherId").asText();
        String teacherToken = teacherNode.path("devActivationToken").asText();

        mockMvc.perform(post("/api/v1/auth/activate")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + facId + "\",\"token\":\"" + teacherToken + "\",\"newPassword\":\"TeacherPass!2026\"}"))
                .andExpect(status().isOk());

        // 5. Assign Teacher to Section A ONLY + verify duplicate 409
        MvcResult assignRes = mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + teacherId + "\",\"subjectId\":\"" + subId + "\",\"sectionId\":\"" + secAId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String assignmentId = objectMapper.readTree(assignRes.getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + teacherId + "\",\"subjectId\":\"" + subId + "\",\"sectionId\":\"" + secAId + "\"}"))
                .andExpect(status().isConflict());

        // 6. Register Student A in Section A & Student B in Section B
        String suffixA = UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String usnA = "1XX26CS" + suffixA;
        MvcResult stARes = mockMvc.perform(post("/api/v1/admin/students")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usnA + "\",\"firstName\":\"Rahul\",\"lastName\":\"Kumar\",\"dateOfBirth\":\"2007-08-15\",\"email\":\"" + usnA.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919900112233\",\"sectionId\":\"" + secAId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String stAToken = objectMapper.readTree(stARes.getResponse().getContentAsString()).path("data").path("devActivationToken").asText();

        String suffixB = UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String usnB = "1XX26CS" + suffixB;
        mockMvc.perform(post("/api/v1/admin/students")
                        .session(adminSession)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usnB + "\",\"firstName\":\"Meera\",\"lastName\":\"Nair\",\"dateOfBirth\":\"2007-05-10\",\"email\":\"" + usnB.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919900112244\",\"sectionId\":\"" + secBId + "\"}"))
                .andExpect(status().isCreated());

        // Activate Student A
        mockMvc.perform(post("/api/v1/auth/activate")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + usnA + "\",\"token\":\"" + stAToken + "\",\"newPassword\":\"StudentPass!2026\"}"))
                .andExpect(status().isOk());

        // 7. Admin Directory search
        mockMvc.perform(get("/api/v1/admin/students?search=" + usnA).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        // 8. Teacher Portal Scoping & RBAC
        MockHttpSession teacherSession = loginAs(facId, "TeacherPass!2026");
        mockMvc.perform(get("/api/v1/admin/dashboard").session(teacherSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/teacher/dashboard").session(teacherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignedSubjectsCount").value(1))
                .andExpect(jsonPath("$.data.distinctAssignedStudentsCount").value(1));
        MvcResult teacherStudentsRes = mockMvc.perform(get("/api/v1/teacher/students").session(teacherSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andReturn();
        assertThat(teacherStudentsRes.getResponse().getContentAsString()).contains(usnA);
        assertThat(teacherStudentsRes.getResponse().getContentAsString()).doesNotContain(usnB);

        // 9. Student Portal Scoping & RBAC
        MockHttpSession studentSession = loginAs(usnA, "StudentPass!2026");
        mockMvc.perform(get("/api/v1/teacher/dashboard").session(studentSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/student/dashboard").session(studentSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profile.usn").value(usnA))
                .andExpect(jsonPath("$.data.registeredSubjectsCount").value(1))
                .andExpect(jsonPath("$.data.subjects[0].subjectCode").value(subCode));

        // 10. Deactivate assignment preserves history
        mockMvc.perform(patch("/api/v1/admin/faculty-assignments/" + assignmentId + "/deactivate")
                        .session(adminSession)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));
    }
}
