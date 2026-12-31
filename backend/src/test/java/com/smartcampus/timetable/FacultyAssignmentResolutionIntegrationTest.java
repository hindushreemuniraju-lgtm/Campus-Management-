package com.smartcampus.timetable;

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
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import com.smartcampus.timetable.persistence.repository.TimetableImportEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportJobJpaRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class FacultyAssignmentResolutionIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private SubjectJpaRepository subjectRepository;
    @Autowired private FacultyAssignmentJpaRepository assignmentRepository;
    @Autowired private TimetableImportJobJpaRepository jobRepository;
    @Autowired private TimetableImportEntryJpaRepository importEntryRepository;

    private String adminId;

    @BeforeEach
    void setupAdmin() {
        adminId = "ADMFA_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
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
    void matchesExistingFacultyByHonorificNameAndInitialsBulkCreatesAssignmentsFixesTimingNameAndPublishes() throws Exception {
        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        // Setup academic context
        String deptCode = "FR" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"CSE Dept\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String yearLabel = "2033-" + UUID.randomUUID().toString().substring(0, 2);
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"" + yearLabel + "\",\"startDate\":\"2033-08-01\",\"endDate\":\"2034-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2033-08-01\",\"endDate\":\"2033-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String roomCode = "R" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"" + roomCode + "\",\"roomName\":\"Room 109\",\"building\":\"Main\",\"roomType\":\"CLASSROOM\",\"capacity\":60}"))
                .andExpect(status().isCreated());

        // Existing period P1 with mismatched timing (03:30-04:30 vs doc 09:00-09:55)
        int pNum = 850 + (int) (Math.random() * 100);
        String p1Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + pNum + ",\"label\":\"FP1\",\"startTime\":\"03:30\",\"endTime\":\"04:30\",\"periodType\":\"TEACHING\",\"displayOrder\":" + pNum + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Simulate legacy subject with period timing as its name!
        UUID subId = UUID.randomUUID();
        subjectRepository.save(new SubjectEntity(
                subId, new com.smartcampus.common.domain.SubjectCode("FRCS301"), "09:00-09:55", (short) 4, SubjectType.THEORY, true));

        // Existing teacher Ayesha Khanam (NO assignment yet!) + co-faculty initials KGJ / KGM
        String t1Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"FAC901T\",\"firstName\":\"Ayesha\",\"lastName\":\"Khanam\",\"email\":\"ayesha.t@campus.edu\",\"mobileNumber\":\"+919876511101\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Assistant Professor\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("teacherId").asText();

        Instant now = Instant.now();
        UUID jobId = UUID.randomUUID();
        TimetableImportJobEntity job = new TimetableImportJobEntity(
                jobId, "existing_37.jpeg", "image/jpeg", ImportSourceFormat.JPEG, 2048L, "sha256",
                null, 1, null, UUID.fromString(yearId), UUID.fromString(deptId), UUID.fromString(semId),
                UUID.fromString(secId), LocalDate.of(2033, 8, 1), LocalDate.of(2033, 12, 20),
                ImportJobStatus.REVIEW_REQUIRED, adminId, now, now.plusSeconds(3600)
        );
        job.setExtractionMethod("IMAGE_OCR");
        jobRepository.save(job);

        TimetableImportEntryEntity entry = new TimetableImportEntryEntity(
                UUID.randomUUID(), jobId, 0, 1, ImportMatchStatus.MISSING_REQUIRED, now
        );
        entry.setDayOfWeek(DayOfWeek.MONDAY);
        entry.setRawPeriodText("P" + pNum);
        entry.setPeriodId(UUID.fromString(p1Id));
        entry.setRawTimeText("09:00-09:55");
        entry.setStartTime(LocalTime.of(9, 0));
        entry.setEndTime(LocalTime.of(9, 55));
        entry.setRawSubjectText("FRCS301");
        entry.setRawFacultyText("Mrs. Ayesha Khanam");
        entry.setRawRoomText(roomCode);
        entry.setClassType(ClassType.LECTURE);
        importEntryRepository.save(entry);

        // 1. Inspect job -> MUST detect subject timing issue AND match Mrs. Ayesha Khanam -> FAC901T (EXACT_NAME) AND period mismatch!
        JsonNode summary = objectMapper.readTree(mockMvc.perform(get("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId)
                        .session(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("resolutionSummary");

        assertThat(summary.path("subjectTimingIssues")).hasSize(1);
        assertThat(summary.path("subjectTimingIssues").get(0).path("subjectCode").asText()).isEqualTo("FRCS301");
        assertThat(summary.path("missingAssignments")).hasSize(1);
        assertThat(summary.path("missingAssignments").get(0).path("matchedFacultyId").asText()).isEqualTo("FAC901T");
        assertThat(summary.path("missingAssignments").get(0).path("readyToCreate").asBoolean()).isTrue();
        assertThat(summary.path("periodTimingMismatches")).hasSize(1);

        // 2. Bulk create missing assignment TWICE -> idempotent (zero duplicate assignments created!)
        String createAssignJson = "{\"items\":[{\"teacherId\":\"" + t1Id + "\",\"subjectId\":\"" + subId + "\",\"facultyToken\":\"Mrs. Ayesha Khanam\",\"saveAlias\":true}]}";
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/create-missing-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(createAssignJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resolutionSummary.missingAssignments.length()").value(0));

        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/create-missing-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(createAssignJson))
                .andExpect(status().isOk());

        assertThat(assignmentRepository.findBySectionIdAndActiveTrue(UUID.fromString(secId))).hasSize(1);

        // 3. Resolve period mismatch safely via UPDATE_PERIOD (03:30-04:30 -> 09:00-09:55)
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/resolve-period-mismatch")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodId\":\"" + p1Id + "\",\"action\":\"UPDATE_PERIOD\",\"newStartTime\":\"09:00\",\"newEndTime\":\"09:55\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.job.jobStatus").value("READY_TO_PUBLISH"));

        // 4. Publication MUST still be blocked while FRCS301's name is "09:00-09:55"!
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/publish")
                        .session(admin).with(csrf()))
                .andExpect(status().isBadRequest());

        // 5. Reject replacing subject name with another timing, then save real verified name
        mockMvc.perform(patch("/api/v1/admin/subjects/" + subId)
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"10:00-10:55\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/v1/admin/subjects/" + subId)
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mathematics for Computer Science\"}"))
                .andExpect(status().isOk());

        // 6. Now publish succeeds cleanly without repeating OCR!
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/publish")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));
    }
}
