package com.smartcampus.timetable;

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
import com.smartcampus.common.domain.UserRole;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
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
class Phase6TimetableIntegrationTest {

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
        adminId = "ADM6_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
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
    void fullTimetableLifecycleUploadConflictDetectionAndRoleScoping() throws Exception {
        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        // 1. Classroom creation + duplicate 409 + invalid capacity 400
        String roomCode = "R" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        MvcResult roomRes = mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"" + roomCode + "\",\"roomName\":\"CS Hall\",\"building\":\"Block A\",\"roomType\":\"CLASSROOM\",\"capacity\":60}"))
                .andExpect(status().isCreated())
                .andReturn();
        String roomId = objectMapper.readTree(roomRes.getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"" + roomCode + "\",\"roomName\":\"Dup\",\"building\":\"A\",\"roomType\":\"CLASSROOM\",\"capacity\":40}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"BAD01\",\"roomName\":\"Bad\",\"building\":\"A\",\"roomType\":\"CLASSROOM\",\"capacity\":0}"))
                .andExpect(status().isBadRequest());

        // 2. Period creation + overlapping period 409 + break period
        int pNum = 100 + (int) (Math.random() * 800);
        MvcResult p1Res = mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + pNum + ",\"label\":\"Period 1\",\"startTime\":\"09:00\",\"endTime\":\"10:00\",\"periodType\":\"TEACHING\",\"displayOrder\":" + pNum + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        String p1Id = objectMapper.readTree(p1Res.getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + (pNum + 1) + ",\"label\":\"Overlap\",\"startTime\":\"09:30\",\"endTime\":\"10:30\",\"periodType\":\"TEACHING\",\"displayOrder\":" + (pNum + 1) + "}"))
                .andExpect(status().isConflict());

        MvcResult breakRes = mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + (pNum + 2) + ",\"label\":\"Break\",\"startTime\":\"10:00\",\"endTime\":\"10:15\",\"periodType\":\"BREAK\",\"displayOrder\":" + (pNum + 2) + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        String breakId = objectMapper.readTree(breakRes.getResponse().getContentAsString()).path("data").path("id").asText();

        // 3. Academic setup: Dept, Year, Sem, Sec A & Sec B, Subject, Teacher, Student
        String deptCode = "TT" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"Timetable Dept\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String yearLabel = "2029-" + UUID.randomUUID().toString().substring(0, 2);
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"" + yearLabel + "\",\"startDate\":\"2029-08-01\",\"endDate\":\"2030-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2029-08-01\",\"endDate\":\"2029-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String secAId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String secBId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"B\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String subCode = "TT" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String subId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + subCode + "\",\"name\":\"Algorithms\",\"credits\":4,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String facId = "TF" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        JsonNode tNode = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + facId + "\",\"firstName\":\"Ravi\",\"lastName\":\"Sharma\",\"email\":\"" + facId.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919876500001\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Professor\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        String teacherId = tNode.path("teacherId").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + facId + "\",\"token\":\"" + tNode.path("devActivationToken").asText() + "\",\"newPassword\":\"TeacherPass!2026\"}"))
                .andExpect(status().isOk());

        String assignAId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + teacherId + "\",\"subjectId\":\"" + subId + "\",\"sectionId\":\"" + secAId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String assignBId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + teacherId + "\",\"subjectId\":\"" + subId + "\",\"sectionId\":\"" + secBId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String usn = "1XX29CS" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        JsonNode stNode = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/students")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usn + "\",\"firstName\":\"Kiran\",\"lastName\":\"Das\",\"dateOfBirth\":\"2008-03-10\",\"email\":\"" + usn.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919900110011\",\"sectionId\":\"" + secAId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + usn + "\",\"token\":\"" + stNode.path("devActivationToken").asText() + "\",\"newPassword\":\"StudentPass!2026\"}"))
                .andExpect(status().isOk());

        // 4. Draft creation + Break rejection + Entry addition + Draft privacy check
        String draftAId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionId\":\"" + secAId + "\",\"effectiveFrom\":\"2029-08-01\",\"effectiveTo\":\"2029-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Break period rejected
        mockMvc.perform(post("/api/v1/admin/timetables/" + draftAId + "/entries")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"MONDAY\",\"periodId\":\"" + breakId + "\",\"subjectId\":\"" + subId + "\",\"facultyAssignmentId\":\"" + assignAId + "\",\"classroomId\":\"" + roomId + "\",\"classType\":\"LECTURE\"}"))
                .andExpect(status().isConflict());

        // Valid entry added to DRAFT
        mockMvc.perform(post("/api/v1/admin/timetables/" + draftAId + "/entries")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"MONDAY\",\"periodId\":\"" + p1Id + "\",\"subjectId\":\"" + subId + "\",\"facultyAssignmentId\":\"" + assignAId + "\",\"classroomId\":\"" + roomId + "\",\"classType\":\"LECTURE\"}"))
                .andExpect(status().isCreated());

        // Student sees published=false while timetable is still DRAFT
        MockHttpSession student = login(usn, "StudentPass!2026");
        mockMvc.perform(get("/api/v1/student/timetable?weekStart=2029-08-06").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.published").value(false));

        // 5. Publish Draft A -> now visible to Student & Teacher
        mockMvc.perform(post("/api/v1/admin/timetables/" + draftAId + "/publish").session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        mockMvc.perform(get("/api/v1/student/timetable?weekStart=2029-08-06").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.published").value(true))
                .andExpect(jsonPath("$.data.slots[0].subjectCode").value(subCode));

        MockHttpSession teacher = login(facId, "TeacherPass!2026");
        mockMvc.perform(get("/api/v1/teacher/timetable?weekStart=2029-08-06").session(teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slots[0].subjectCode").value(subCode));

        // 6. Conflict rejection: Draft B trying to use same lecturer/classroom at MONDAY Period pNum
        String draftBId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionId\":\"" + secBId + "\",\"effectiveFrom\":\"2029-08-01\",\"effectiveTo\":\"2029-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/admin/timetables/" + draftBId + "/entries")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"MONDAY\",\"periodId\":\"" + p1Id + "\",\"subjectId\":\"" + subId + "\",\"facultyAssignmentId\":\"" + assignBId + "\",\"classroomId\":\"" + roomId + "\",\"classType\":\"LECTURE\"}"))
                .andExpect(status().isConflict());

        // 7. CSV formula rejection & Excel upload preview + confirm as DRAFT
        String badCsv = "academic_year,department_code,semester,section,day_of_week,period_number,subject_code,faculty_id,classroom_code,class_type\n"
                + yearLabel + "," + deptCode + ",3,B,TUESDAY," + pNum + "," + subCode + "," + facId + "," + roomCode + ",=CMD()\n";
        MockMultipartFile badFile = new MockMultipartFile("file", "bad.csv", "text/csv", badCsv.getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/v1/admin/timetables/import/preview")
                        .file(badFile)
                        .param("academicYearId", yearId).param("departmentId", deptId)
                        .param("semesterId", semId).param("sectionId", secBId)
                        .param("effectiveFrom", "2029-08-01").param("effectiveTo", "2029-12-20")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readyToConfirm").value(false));

        // Valid Excel upload preview + confirm
        byte[] xlsxBytes;
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet s = wb.createSheet("TT");
            Row h = s.createRow(0);
            String[] cols = {"academic_year", "department_code", "semester", "section", "day_of_week", "period_number", "subject_code", "faculty_id", "classroom_code", "class_type"};
            for (int i = 0; i < cols.length; i++) h.createCell(i).setCellValue(cols[i]);
            Row r = s.createRow(1);
            String[] vals = {yearLabel, deptCode, "3", "B", "TUESDAY", String.valueOf(pNum), subCode, facId, roomCode, "LECTURE"};
            for (int i = 0; i < vals.length; i++) r.createCell(i).setCellValue(vals[i]);
            wb.write(out);
            xlsxBytes = out.toByteArray();
        }
        MockMultipartFile xlsxFile = new MockMultipartFile("file", "sec_b.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsxBytes);
        MvcResult previewRes = mockMvc.perform(multipart("/api/v1/admin/timetables/import/preview")
                        .file(xlsxFile)
                        .param("academicYearId", yearId).param("departmentId", deptId)
                        .param("semesterId", semId).param("sectionId", secBId)
                        .param("effectiveFrom", "2029-08-01").param("effectiveTo", "2029-12-20")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readyToConfirm").value(true))
                .andReturn();
        String batchId = objectMapper.readTree(previewRes.getResponse().getContentAsString()).path("data").path("batchId").asText();

        mockMvc.perform(post("/api/v1/admin/timetables/import/confirm")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"batchId\":\"" + batchId + "\",\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionId\":\"" + secBId + "\",\"effectiveFrom\":\"2029-08-01\",\"effectiveTo\":\"2029-12-20\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"));

        // 8. Export & RBAC checks
        MvcResult csvExport = mockMvc.perform(get("/api/v1/student/timetable/export/csv?weekStart=2029-08-06").session(student))
                .andExpect(status().isOk()).andReturn();
        assertThat(csvExport.getResponse().getContentAsString()).contains(subCode);
        mockMvc.perform(get("/api/v1/admin/timetables/overview").session(student)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/timetables/overview").session(teacher)).andExpect(status().isForbidden());
    }
}
