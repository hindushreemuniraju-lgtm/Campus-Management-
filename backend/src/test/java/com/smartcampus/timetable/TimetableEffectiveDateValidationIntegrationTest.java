package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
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
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import com.smartcampus.timetable.persistence.repository.TimetableImportEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportJobJpaRepository;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class TimetableEffectiveDateValidationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TimetableImportJobJpaRepository jobRepository;
    @Autowired private TimetableImportEntryJpaRepository entryRepository;

    private String adminId;

    @BeforeEach
    void setupAdmin() {
        adminId = "ADMDT_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN)
                .orElseGet(() -> roleRepository.save(new RoleEntity(UUID.randomUUID(), UserRole.ADMIN)));
        userRepository.save(new UserEntity(
                UUID.randomUUID(), adminId, passwordEncoder.encode("StrongAdminPass!2026"),
                AccountStatus.ACTIVE, false, null, null, Set.of(adminRole)
        ));
    }

    private MockHttpSession login() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + adminId + "\",\"password\":\"StrongAdminPass!2026\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    @Test
    void enforcesInclusiveAcademicYearBoundaryDatesAcrossPreviewDraftAutoResolveAndPublish() throws Exception {
        MockHttpSession admin = login();

        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"CSDT\",\"name\":\"Computer Science Dates\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"2026-27\",\"startDate\":\"2026-08-01\",\"endDate\":\"2027-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2026-08-01\",\"endDate\":\"2026-12-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String subjId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"DT301\",\"name\":\"Date Validation Subject\",\"credits\":4,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String roomId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"D-101\",\"roomName\":\"Date Room\",\"building\":\"Main\",\"roomType\":\"CLASSROOM\",\"capacity\":60}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String periodId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":1,\"label\":\"Period 1\",\"startTime\":\"09:00\",\"endTime\":\"09:55\",\"periodType\":\"TEACHING\",\"displayOrder\":1}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String teacherId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"FACDT1\",\"firstName\":\"Anita\",\"lastName\":\"Rao\",\"email\":\"anita.dt@example.com\",\"mobileNumber\":\"+919000500001\",\"departmentCode\":\"CSDT\",\"designation\":\"Assistant Professor\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("teacherId").asText();
        String assignId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + teacherId + "\",\"subjectId\":\"" + subjId + "\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // 1. Direct draft creation: exact inclusive boundaries MUST succeed with ZERO timezone shift
        JsonNode startBoundaryDraft = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId
                                + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"2026-08-01\",\"effectiveTo\":\"2026-08-01\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(startBoundaryDraft.path("effectiveFrom").asText()).isEqualTo("2026-08-01");
        assertThat(startBoundaryDraft.path("effectiveTo").asText()).isEqualTo("2026-08-01");

        JsonNode endBoundaryDraft = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId
                                + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"2027-05-31\",\"effectiveTo\":\"2027-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(endBoundaryDraft.path("effectiveFrom").asText()).isEqualTo("2027-05-31");
        assertThat(endBoundaryDraft.path("effectiveTo").asText()).isEqualTo("2027-05-31");

        // Reject 1 day before start, 1 day after end, and inverted range
        mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId
                                + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"2026-07-31\",\"effectiveTo\":\"2027-05-31\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId
                                + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"2026-08-01\",\"effectiveTo\":\"2027-06-01\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId
                                + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"2026-10-10\",\"effectiveTo\":\"2026-09-10\"}"))
                .andExpect(status().isBadRequest());

        // 2. Legacy spreadsheet preview enforces inclusive bounds
        MockMultipartFile csv = new MockMultipartFile(
                "file", "tt.csv", "text/csv",
                "academic_year,department_code,semester,section,day_of_week,period_number,subject_code,faculty_id,classroom_code,class_type\n2026-27,CSDT,3,A,MONDAY,1,DT301,FACDT1,D-101,LECTURE\n".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(MockMvcRequestBuilders.multipart("/api/v1/admin/timetables/import/preview")
                        .file(csv).param("academicYearId", yearId).param("departmentId", deptId)
                        .param("semesterId", semId).param("sectionId", secId)
                        .param("effectiveFrom", "2026-07-31").param("effectiveTo", "2027-05-31")
                        .session(admin).with(csrf()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(MockMvcRequestBuilders.multipart("/api/v1/admin/timetables/import/preview")
                        .file(csv).param("academicYearId", yearId).param("departmentId", deptId)
                        .param("semesterId", semId).param("sectionId", secId)
                        .param("effectiveFrom", "2026-08-01").param("effectiveTo", "2027-05-31")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readyToConfirm").value(true));

        // 3. Intelligent import upload rejects 2026-07-31 and preserves exact 2026-08-01 / 2027-05-31
        mockMvc.perform(MockMvcRequestBuilders.multipart("/api/v1/admin/timetables/intelligent-import/jobs")
                        .file(csv).param("academicYearId", yearId).param("departmentId", deptId)
                        .param("semesterId", semId).param("sectionId", secId)
                        .param("effectiveFrom", "2026-07-31").param("effectiveTo", "2027-05-31")
                        .session(admin).with(csrf()))
                .andExpect(status().isBadRequest());

        JsonNode uploaded = objectMapper.readTree(mockMvc.perform(
                        MockMvcRequestBuilders.multipart("/api/v1/admin/timetables/intelligent-import/jobs")
                                .file(csv).param("academicYearId", yearId).param("departmentId", deptId)
                                .param("semesterId", semId).param("sectionId", secId)
                                .param("effectiveFrom", "2026-08-01").param("effectiveTo", "2027-05-31")
                                .session(admin).with(csrf()))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString()).path("data").path("job");
        assertThat(uploaded.path("effectiveFrom").asText()).isEqualTo("2026-08-01");
        assertThat(uploaded.path("effectiveTo").asText()).isEqualTo("2027-05-31");

        // 4. Mirror live dadfd7b7 bug: stored job with effective_from = 2026-07-31
        Instant now = Instant.now();
        UUID staleJobId = UUID.randomUUID();
        TimetableImportJobEntity staleJob = new TimetableImportJobEntity(
                staleJobId, "stale.csv", "text/csv", ImportSourceFormat.CSV, 50, "abc123",
                null, 1, null, UUID.fromString(yearId), UUID.fromString(deptId),
                UUID.fromString(semId), UUID.fromString(secId),
                LocalDate.of(2026, 7, 31), LocalDate.of(2027, 5, 31),
                ImportJobStatus.READY_TO_PUBLISH, adminId, now, now.plusSeconds(3600));
        jobRepository.save(staleJob);

        TimetableImportEntryEntity ent = new TimetableImportEntryEntity(
                UUID.randomUUID(), staleJobId, 0, 1, ImportMatchStatus.EXACT_MATCH, now);
        ent.setDayOfWeek(DayOfWeek.MONDAY); ent.setRawPeriodText("P1");
        ent.setStartTime(LocalTime.of(9, 0)); ent.setEndTime(LocalTime.of(9, 55));
        ent.setPeriodId(UUID.fromString(periodId)); ent.setSubjectId(UUID.fromString(subjId));
        ent.setFacultyAssignmentId(UUID.fromString(assignId)); ent.setClassroomId(UUID.fromString(roomId));
        ent.setRawSubjectText("DT301"); ent.setRawFacultyText("FACDT1"); ent.setRawRoomText("D-101");
        ent.setResolvedByAdmin(true);
        entryRepository.save(ent);

        // Auto Resolve MUST report DATE blocker and publish MUST reject 2026-07-31
        JsonNode arPreview = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/admin/timetables/intelligent-import/jobs/" + staleJobId + "/auto-resolve/preview")
                                .session(admin).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(arPreview.path("blockers").toString()).contains("DATE").contains("2026-07-31");

        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + staleJobId + "/publish")
                        .session(admin).with(csrf()))
                .andExpect(status().isBadRequest());

        // Revalidate keeps REVIEW_REQUIRED while stored date is 2026-07-31
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + staleJobId + "/revalidate")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.job.jobStatus").value("REVIEW_REQUIRED"));

        // Fix via PATCH /context to exact inclusive boundaries 2026-08-01..2027-05-31
        mockMvc.perform(patch("/api/v1/admin/timetables/intelligent-import/jobs/" + staleJobId + "/context")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId
                                + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"2026-08-01\",\"effectiveTo\":\"2027-05-31\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.job.effectiveFrom").value("2026-08-01"))
                .andExpect(jsonPath("$.data.job.effectiveTo").value("2027-05-31"))
                .andExpect(jsonPath("$.data.job.jobStatus").value("READY_TO_PUBLISH"));

        // Publish succeeds with exact same boundary dates!
        JsonNode published = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/admin/timetables/intelligent-import/jobs/" + staleJobId + "/publish")
                                .session(admin).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(published.path("status").asText()).isEqualTo("PUBLISHED");
        assertThat(published.path("effectiveFrom").asText()).isEqualTo("2026-08-01");
        assertThat(published.path("effectiveTo").asText()).isEqualTo("2027-05-31");

        // Confirm audit trail recorded date correction without repeating OCR
        String auditJson = mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .get("/api/v1/admin/audit-logs?page=0&size=50").session(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(auditJson)
                .contains("TIMETABLE_OCR_DATES_UPDATED")
                .contains("2026-07-31..2027-05-31 -> 2026-08-01..2027-05-31");
    }
}
