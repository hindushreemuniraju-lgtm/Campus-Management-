package com.smartcampus.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.attendance.persistence.repository.AttendanceCorrectionAuditJpaRepository;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.UserRole;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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
class Phase8CorrectionIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AttendanceCorrectionAuditJpaRepository auditRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private String adminId;

    @BeforeEach
    void setupAdmin() {
        adminId = "ADM8_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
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
    void endToEndCorrectionWorkflowAuthorizationConcurrencyAndDatabaseProtection() throws Exception {
        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        LocalDate campusToday = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        LocalDate classDate = campusToday.getDayOfWeek() == DayOfWeek.SUNDAY ? campusToday.minusDays(1) : campusToday;
        LocalDate termStart = classDate.minusDays(15);
        LocalDate termEnd = classDate.plusDays(60);

        String deptCode = "CR" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"Correction Dept\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"C" + UUID.randomUUID().toString().substring(0, 6) + "\",\"startDate\":\"" + termStart + "\",\"endDate\":\"" + termEnd + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"" + termStart + "\",\"endDate\":\"" + termEnd + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String subCode = "CR" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String subId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + subCode + "\",\"name\":\"Networks\",\"credits\":4,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String roomId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"CR" + UUID.randomUUID().toString().substring(0, 4).toUpperCase() + "\",\"roomName\":\"Hall\",\"building\":\"Main\",\"roomType\":\"CLASSROOM\",\"capacity\":60}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        int pNum = 200 + (int) (Math.random() * 700);
        String pId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + pNum + ",\"label\":\"Early\",\"startTime\":\"00:05\",\"endTime\":\"00:55\",\"periodType\":\"TEACHING\",\"displayOrder\":" + pNum + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String fac1 = "C1" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        JsonNode t1 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + fac1 + "\",\"firstName\":\"Ananya\",\"lastName\":\"Sharma\",\"email\":\"" + fac1.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919876533333\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Prof\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        String t1Id = t1.path("teacherId").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + fac1 + "\",\"token\":\"" + t1.path("devActivationToken").asText() + "\",\"newPassword\":\"TeacherPass!2026\"}"))
                .andExpect(status().isOk());

        String fac2 = "C2" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        JsonNode t2 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + fac2 + "\",\"firstName\":\"Other\",\"lastName\":\"Lecturer\",\"email\":\"" + fac2.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919876544444\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Prof\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + fac2 + "\",\"token\":\"" + t2.path("devActivationToken").asText() + "\",\"newPassword\":\"TeacherPass!2026\"}"))
                .andExpect(status().isOk());

        String assignId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + t1Id + "\",\"subjectId\":\"" + subId + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"" + termStart + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String usn1 = "1XX28CR" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        JsonNode s1 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/students")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usn1 + "\",\"firstName\":\"Rahul\",\"lastName\":\"Kumar\",\"dateOfBirth\":\"2007-08-15\",\"email\":\"" + usn1.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919900333333\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        String st1Id = s1.path("studentId").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + usn1 + "\",\"token\":\"" + s1.path("devActivationToken").asText() + "\",\"newPassword\":\"StudentPass!2026\"}"))
                .andExpect(status().isOk());

        String usn2 = "1XX28CR" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        JsonNode s2 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/students")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usn2 + "\",\"firstName\":\"Meera\",\"lastName\":\"Patel\",\"dateOfBirth\":\"2007-09-10\",\"email\":\"" + usn2.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919900444444\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        String st2Id = s2.path("studentId").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + usn2 + "\",\"token\":\"" + s2.path("devActivationToken").asText() + "\",\"newPassword\":\"StudentPass!2026\"}"))
                .andExpect(status().isOk());

        String ttId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"" + termStart + "\",\"effectiveTo\":\"" + termEnd + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String entryId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables/" + ttId + "/entries")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"" + classDate.getDayOfWeek().name() + "\",\"periodId\":\"" + pId + "\",\"subjectId\":\"" + subId + "\",\"facultyAssignmentId\":\"" + assignId + "\",\"classroomId\":\"" + roomId + "\",\"classType\":\"LECTURE\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/admin/timetables/" + ttId + "/publish").session(admin).with(csrf())).andExpect(status().isOk());

        MockHttpSession teacher1 = login(fac1, "TeacherPass!2026");
        MockHttpSession teacher2 = login(fac2, "TeacherPass!2026");
        MockHttpSession student1 = login(usn1, "StudentPass!2026");
        MockHttpSession student2 = login(usn2, "StudentPass!2026");

        // Submit attendance with both students ABSENT
        MvcResult sessRes = mockMvc.perform(post("/api/v1/teacher/attendance/sessions")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timetableEntryId\":\"" + entryId + "\",\"classDate\":\"" + classDate + "\"}"))
                .andExpect(status().isOk()).andReturn();
        JsonNode sessData = objectMapper.readTree(sessRes.getResponse().getContentAsString()).path("data");
        String sessionId = sessData.path("session").path("id").asText();
        long version = sessData.path("session").path("version").asLong();
        String rec1Id = null;
        String rec2Id = null;
        for (JsonNode r : sessData.path("roster")) {
            if (r.path("studentId").asText().equals(st1Id)) rec1Id = r.path("recordId").asText();
            if (r.path("studentId").asText().equals(st2Id)) rec2Id = r.path("recordId").asText();
        }

        mockMvc.perform(post("/api/v1/teacher/attendance/sessions/" + sessionId + "/submit")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + version + ",\"marks\":[{\"studentId\":\"" + st1Id + "\",\"status\":\"ABSENT\"},{\"studentId\":\"" + st2Id + "\",\"status\":\"ABSENT\"}]}"))
                .andExpect(status().isOk());

        // 1. Cross-student request rejected (403) & student1 requests correction for rec1Id
        mockMvc.perform(post("/api/v1/student/attendance/correction-requests")
                        .session(student2).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attendanceRecordId\":\"" + rec1Id + "\",\"explanation\":\"Not mine\"}"))
                .andExpect(status().isForbidden());

        String req1Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/student/attendance/correction-requests")
                        .session(student1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attendanceRecordId\":\"" + rec1Id + "\",\"explanation\":\"I was seated in row 2\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Duplicate pending request rejected (409)
        mockMvc.perform(post("/api/v1/student/attendance/correction-requests")
                        .session(student1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attendanceRecordId\":\"" + rec1Id + "\",\"explanation\":\"Duplicate\"}"))
                .andExpect(status().isConflict());

        // 2. Unauthorized teacher, Admin, Student direct correction rejected (403)
        mockMvc.perform(post("/api/v1/teacher/attendance/correction-requests/" + req1Id + "/approve")
                        .session(teacher2).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Other teacher\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/teacher/attendance/records/" + rec1Id + "/correct")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Admin override\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/teacher/attendance/records/" + rec1Id + "/correct")
                        .session(student1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Student self\"}"))
                .andExpect(status().isForbidden());

        // 3. Concurrent approval race: 2 threads race on req1Id -> exactly 1 succeeds (200) and 1 fails (409)
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Integer> approveTask = () -> mockMvc.perform(post("/api/v1/teacher/attendance/correction-requests/" + req1Id + "/approve")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Verified attendance sheet\"}"))
                .andReturn().getResponse().getStatus();
        List<Future<Integer>> futures = pool.invokeAll(List.of(approveTask, approveTask));
        pool.shutdown();
        List<Integer> statuses = List.of(futures.get(0).get(), futures.get(1).get());
        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(auditRepository.existsByAttendanceRecordId(UUID.fromString(rec1Id))).isTrue();

        // 4. Student 1 percentage recalculated from 0% to 100.00% without changing denominator (totalConductedSessions = 1)
        mockMvc.perform(get("/api/v1/student/attendance/summary").session(student1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalConductedSessions").value(1))
                .andExpect(jsonPath("$.data.overallPercentage").value(100.0));

        // 5. Direct correction on rec2Id (resolving nothing or pending) & DB trigger protection
        String req2Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/student/attendance/correction-requests")
                        .session(student2).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attendanceRecordId\":\"" + rec2Id + "\",\"explanation\":\"Present\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/teacher/attendance/records/" + rec2Id + "/correct")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Parent confirmed\"}"))
                .andExpect(status().isOk());

        // Verify pending request req2Id was automatically resolved to APPROVED
        mockMvc.perform(get("/api/v1/student/attendance/correction-requests/" + req2Id).session(student2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requestStatus").value("APPROVED"));

        // 6. Database-level trigger protection: deleting submitted record or reverting PRESENT -> ABSENT fails
        UUID rec1Uuid = UUID.fromString(rec1Id);
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM attendance_records WHERE id = ?", rec1Uuid))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("UPDATE attendance_records SET current_status = 'ABSENT' WHERE id = ?", rec1Uuid))
                .isInstanceOf(DataAccessException.class);

        // 7. Admin read-only oversight & CSV export
        mockMvc.perform(get("/api/v1/admin/attendance/corrections/overview").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.approvedRequests").isNumber());

        MvcResult csv = mockMvc.perform(get("/api/v1/admin/attendance/corrections/export/csv").session(admin))
                .andExpect(status().isOk()).andReturn();
        assertThat(csv.getResponse().getContentAsString()).contains(usn1).contains(usn2);
    }
}
