package com.smartcampus.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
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
class Phase7AttendanceIntegrationTest {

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
        adminId = "ADM7_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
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
    void fullAttendanceLifecycleValidationPercentageAndSecurity() throws Exception {
        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        // Use yesterday if today is Sunday so scheduled weekday is always MONDAY..SATURDAY and startTime 00:01 has already started
        LocalDate campusToday = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        LocalDate classDate = campusToday.getDayOfWeek() == DayOfWeek.SUNDAY ? campusToday.minusDays(1) : campusToday;
        if (classDate.getDayOfWeek() == DayOfWeek.SUNDAY) {
            classDate = classDate.minusDays(1);
        }
        LocalDate futureDate = campusToday.plusDays(1);
        LocalDate termStart = classDate.minusDays(15);
        LocalDate termEnd = classDate.plusDays(60);

        String deptCode = "AT" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"Attendance Dept\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String yearLabel = "Y" + UUID.randomUUID().toString().substring(0, 6);
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"" + yearLabel + "\",\"startDate\":\"" + termStart + "\",\"endDate\":\"" + termEnd + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"" + termStart + "\",\"endDate\":\"" + termEnd + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String subCode = "AT" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String subId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + subCode + "\",\"name\":\"Operating Systems\",\"credits\":4,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String roomCode = "AR" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String roomId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"" + roomCode + "\",\"roomName\":\"Att Hall\",\"building\":\"Main\",\"roomType\":\"CLASSROOM\",\"capacity\":60}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        int pNum = 200 + (int) (Math.random() * 700);
        String pId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + pNum + ",\"label\":\"Early Slot\",\"startTime\":\"00:05\",\"endTime\":\"00:55\",\"periodType\":\"TEACHING\",\"displayOrder\":" + pNum + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Teacher 1 (assigned) and Teacher 2 (unassigned)
        String fac1 = "F1" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        JsonNode t1 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + fac1 + "\",\"firstName\":\"Priya\",\"lastName\":\"Menon\",\"email\":\"" + fac1.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919876511111\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Lecturer\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        String t1Id = t1.path("teacherId").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + fac1 + "\",\"token\":\"" + t1.path("devActivationToken").asText() + "\",\"newPassword\":\"TeacherPass!2026\"}"))
                .andExpect(status().isOk());

        String fac2 = "F2" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        JsonNode t2 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + fac2 + "\",\"firstName\":\"Other\",\"lastName\":\"Prof\",\"email\":\"" + fac2.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919876522222\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Lecturer\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + fac2 + "\",\"token\":\"" + t2.path("devActivationToken").asText() + "\",\"newPassword\":\"TeacherPass!2026\"}"))
                .andExpect(status().isOk());

        String assignId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + t1Id + "\",\"subjectId\":\"" + subId + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"" + termStart + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Register Student 1 & Student 2 in Section A
        String usn1 = "1XX27AT" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        JsonNode s1 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/students")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usn1 + "\",\"firstName\":\"Aarav\",\"lastName\":\"Rao\",\"dateOfBirth\":\"2007-04-12\",\"email\":\"" + usn1.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919900111111\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        String st1Id = s1.path("studentId").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + usn1 + "\",\"token\":\"" + s1.path("devActivationToken").asText() + "\",\"newPassword\":\"StudentPass!2026\"}"))
                .andExpect(status().isOk());

        String usn2 = "1XX27AT" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        JsonNode s2 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/students")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usn2 + "\",\"firstName\":\"Diya\",\"lastName\":\"Nair\",\"dateOfBirth\":\"2007-06-18\",\"email\":\"" + usn2.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919900222222\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        String st2Id = s2.path("studentId").asText();

        // Create DRAFT timetable + add entry -> verify DRAFT rejected for attendance
        String ttId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"" + termStart + "\",\"effectiveTo\":\"" + termEnd + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String entryId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables/" + ttId + "/entries")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"" + classDate.getDayOfWeek().name() + "\",\"periodId\":\"" + pId + "\",\"subjectId\":\"" + subId + "\",\"facultyAssignmentId\":\"" + assignId + "\",\"classroomId\":\"" + roomId + "\",\"classType\":\"LECTURE\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        MockHttpSession teacher1 = login(fac1, "TeacherPass!2026");
        MockHttpSession teacher2 = login(fac2, "TeacherPass!2026");
        MockHttpSession student1 = login(usn1, "StudentPass!2026");

        // 1. Draft timetable rejected
        mockMvc.perform(post("/api/v1/teacher/attendance/sessions")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timetableEntryId\":\"" + entryId + "\",\"classDate\":\"" + classDate + "\"}"))
                .andExpect(status().isConflict());

        // Publish timetable
        mockMvc.perform(post("/api/v1/admin/timetables/" + ttId + "/publish").session(admin).with(csrf()))
                .andExpect(status().isOk());

        // 2. Future date rejected & unauthorized teacher rejected
        mockMvc.perform(post("/api/v1/teacher/attendance/sessions")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timetableEntryId\":\"" + entryId + "\",\"classDate\":\"" + futureDate + "\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/teacher/attendance/sessions")
                        .session(teacher2).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timetableEntryId\":\"" + entryId + "\",\"classDate\":\"" + classDate + "\"}"))
                .andExpect(status().isForbidden());

        // 3. Eligible classes & create session + idempotent reopen
        mockMvc.perform(get("/api/v1/teacher/attendance/eligible-classes?date=" + classDate).session(teacher1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].subjectCode").value(subCode));

        MvcResult sessRes = mockMvc.perform(post("/api/v1/teacher/attendance/sessions")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timetableEntryId\":\"" + entryId + "\",\"classDate\":\"" + classDate + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roster.length()").value(2))
                .andReturn();
        JsonNode sessNode = objectMapper.readTree(sessRes.getResponse().getContentAsString()).path("data").path("session");
        String sessionId = sessNode.path("id").asText();
        long version = sessNode.path("version").asLong();

        // 4. Draft update + missing student rejection on submit
        mockMvc.perform(put("/api/v1/teacher/attendance/sessions/" + sessionId + "/draft")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + version + ",\"marks\":[{\"studentId\":\"" + st1Id + "\",\"status\":\"PRESENT\"}]}"))
                .andExpect(status().isOk());

        // Student still has 0 conducted sessions while DRAFT
        mockMvc.perform(get("/api/v1/student/attendance/summary").session(student1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasAttendance").value(false));

        // Submitting incomplete roster fails 400
        mockMvc.perform(post("/api/v1/teacher/attendance/sessions/" + sessionId + "/submit")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + version + ",\"marks\":[{\"studentId\":\"" + st1Id + "\",\"status\":\"PRESENT\"}]}"))
                .andExpect(status().isBadRequest());

        // 5. Complete atomic submit -> SUBMITTED + immutable originalSubmittedAt
        MvcResult submitRes = mockMvc.perform(post("/api/v1/teacher/attendance/sessions/" + sessionId + "/submit")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + version + ",\"marks\":[{\"studentId\":\"" + st1Id + "\",\"status\":\"PRESENT\"},{\"studentId\":\"" + st2Id + "\",\"status\":\"ABSENT\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.sessionStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.session.presentCount").value(1))
                .andExpect(jsonPath("$.data.session.absentCount").value(1))
                .andReturn();
        String submittedAt = objectMapper.readTree(submitRes.getResponse().getContentAsString())
                .path("data").path("session").path("originalSubmittedAt").asText();
        assertThat(submittedAt).isNotBlank();

        // 6. Duplicate submit & post-submission draft edit rejected (409)
        mockMvc.perform(post("/api/v1/teacher/attendance/sessions/" + sessionId + "/submit")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + version + ",\"marks\":[{\"studentId\":\"" + st1Id + "\",\"status\":\"PRESENT\"},{\"studentId\":\"" + st2Id + "\",\"status\":\"ABSENT\"}]}"))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/v1/teacher/attendance/sessions/" + sessionId + "/draft")
                        .session(teacher1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + version + ",\"marks\":[{\"studentId\":\"" + st1Id + "\",\"status\":\"ABSENT\"}]}"))
                .andExpect(status().isConflict());

        // 7. Student sees 100.00% attendance; RBAC blocks student from admin/teacher endpoints
        mockMvc.perform(get("/api/v1/student/attendance/summary").session(student1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasAttendance").value(true))
                .andExpect(jsonPath("$.data.overallPercentage").value(100.0));

        mockMvc.perform(get("/api/v1/admin/attendance/overview").session(student1)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/teacher/attendance/eligible-classes").session(student1)).andExpect(status().isForbidden());

        // 8. Admin read-only overview & CSV export
        mockMvc.perform(get("/api/v1/admin/attendance/overview").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.submittedSessions").isNumber());

        MvcResult csvRes = mockMvc.perform(get("/api/v1/admin/attendance/reports/export/csv").session(admin))
                .andExpect(status().isOk()).andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains(usn1).contains(usn2);
    }
}
