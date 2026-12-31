package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import com.smartcampus.timetable.persistence.repository.TimetableAliasJpaRepository;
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
class TimetableResolutionFixesIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TeacherJpaRepository teacherRepository;
    @Autowired private TimetableAliasJpaRepository aliasRepository;
    @Autowired private TimetableImportJobJpaRepository jobRepository;
    @Autowired private TimetableImportEntryJpaRepository importEntryRepository;

    private String adminId;

    @BeforeEach
    void setupAdmin() {
        adminId = "ADMFX_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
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
    void excludesPlaceholderFacultySeparatesActivitiesBlocksExtendingP1AndRejectsDummyAliases() throws Exception {
        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        String deptCode = "FX" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"Fixes Dept\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String yearLabel = "2034-" + UUID.randomUUID().toString().substring(0, 2);
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"" + yearLabel + "\",\"startDate\":\"2034-08-01\",\"endDate\":\"2035-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2034-08-01\",\"endDate\":\"2034-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Isolated DB has ONLY P1 (09:00-09:55), matching real live state where P2 is missing
        String p1Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":1,\"label\":\"Period 1\",\"startTime\":\"09:00\",\"endTime\":\"09:55\",\"periodType\":\"TEACHING\",\"displayOrder\":1}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Register 1BCS304 Operating Systems as THEORY
        String osSubId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"1BCS304\",\"name\":\"Operating Systems\",\"credits\":4,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        int teachersBefore = teacherRepository.findAll().size();
        int aliasesBefore = aliasRepository.findAll().size();

        Instant now = Instant.now();
        UUID jobId = UUID.randomUUID();
        TimetableImportJobEntity job = new TimetableImportJobEntity(
                jobId, "fixes_test.jpeg", "image/jpeg", ImportSourceFormat.JPEG, 2048L, "sha256fx",
                null, 1, null, UUID.fromString(yearId), UUID.fromString(deptId), UUID.fromString(semId),
                UUID.fromString(secId), LocalDate.of(2034, 8, 1), LocalDate.of(2034, 12, 20),
                ImportJobStatus.REVIEW_REQUIRED, adminId, now, now.plusSeconds(3600)
        );
        job.setExtractionMethod("IMAGE_OCR");
        jobRepository.save(job);

        TimetableImportEntryEntity tut = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 0, 1, ImportMatchStatus.UNRECOGNIZED, now);
        tut.setDayOfWeek(DayOfWeek.MONDAY);
        tut.setRawSubjectText("TUTORIAL");
        tut.setClassType(ClassType.TUTORIAL);
        importEntryRepository.save(tut);

        TimetableImportEntryEntity counsel = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 1, 1, ImportMatchStatus.UNRECOGNIZED, now);
        counsel.setDayOfWeek(DayOfWeek.MONDAY);
        counsel.setRawSubjectText("Counseling");
        counsel.setClassType(ClassType.COUNSELING);
        importEntryRepository.save(counsel);

        TimetableImportEntryEntity deptAct = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 2, 1, ImportMatchStatus.UNRECOGNIZED, now);
        deptAct.setDayOfWeek(DayOfWeek.THURSDAY);
        deptAct.setRawSubjectText("DEPT ACTVITY");
        deptAct.setClassType(ClassType.DEPARTMENT_ACTIVITY);
        importEntryRepository.save(deptAct);

        TimetableImportEntryEntity coreNoFac = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 3, 1, ImportMatchStatus.MISSING_REQUIRED, now);
        coreNoFac.setDayOfWeek(DayOfWeek.TUESDAY);
        coreNoFac.setSubjectId(UUID.fromString(osSubId));
        coreNoFac.setRawSubjectText("1BCS304");
        coreNoFac.setRawFacultyText("(Missing Faculty)");
        coreNoFac.setClassType(ClassType.LECTURE);
        importEntryRepository.save(coreNoFac);

        TimetableImportEntryEntity labSpan = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 4, 1, ImportMatchStatus.SUGGESTED_MATCH, now);
        labSpan.setDayOfWeek(DayOfWeek.WEDNESDAY);
        labSpan.setPeriodId(UUID.fromString(p1Id));
        labSpan.setRawPeriodText("P1");
        labSpan.setStartTime(LocalTime.of(9, 0));
        labSpan.setEndTime(LocalTime.of(10, 50));
        labSpan.setRawSubjectText("GIT LAB");
        labSpan.setRawFacultyText("No faculty listed");
        labSpan.setClassType(ClassType.LAB);
        labSpan.setSpanPeriods(2);
        importEntryRepository.save(labSpan);

        JsonNode summary = objectMapper.readTree(mockMvc.perform(get("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId)
                        .session(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("resolutionSummary");

        // 1. No placeholder labels in missingFaculty
        assertThat(summary.path("missingFaculty")).isEmpty();

        // 2. Activities separated cleanly with policy permissions
        assertThat(summary.path("activitiesWithoutFaculty")).hasSize(5);
        for (JsonNode act : summary.path("activitiesWithoutFaculty")) {
            String ct = act.path("classType").asText();
            if (ct.equals("TUTORIAL") || ct.equals("COUNSELING") || ct.equals("DEPARTMENT_ACTIVITY")) {
                assertThat(act.path("allowWithoutFaculty").asBoolean()).isTrue();
            } else {
                assertThat(act.path("allowWithoutFaculty").asBoolean()).isFalse();
            }
        }

        // 3. Multi-period lab 09:00-10:50 on P1 (09:00-09:55) MUST NOT emit mismatch suggesting extending P1 to 10:50
        assertThat(summary.path("periodTimingMismatches")).isEmpty();

        // 4. Attempting to extend single period P1 to 09:00-10:50 directly is rejected with 409 Conflict
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/resolve-period-mismatch")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodId\":\"" + p1Id + "\",\"action\":\"UPDATE_PERIOD\",\"newStartTime\":\"09:00\",\"newEndTime\":\"10:50\",\"affectedEntryIds\":[\"" + labSpan.getId() + "\"]}"))
                .andExpect(status().isConflict());

        // 5. Reject saving placeholder labels as faculty aliases
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/aliases")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aliasType\":\"FACULTY\",\"aliasText\":\"(Missing Faculty)\",\"targetId\":\"" + UUID.randomUUID() + "\",\"targetLabel\":\"Dummy\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/aliases")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aliasType\":\"FACULTY\",\"aliasText\":\"No faculty listed (TUTORIAL)\",\"targetId\":\"" + UUID.randomUUID() + "\",\"targetLabel\":\"Dummy\"}"))
                .andExpect(status().isBadRequest());

        // 6. Confirm Tutorial, Counseling, and Department Activity without faculty -> zero dummy teachers/aliases created!
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/bulk-resolve-all")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmNoFacultyEntryIds\":[\"" + tut.getId() + "\",\"" + counsel.getId() + "\",\"" + deptAct.getId() + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resolutionSummary.activitiesWithoutFaculty.length()").value(2));

        assertThat(teacherRepository.findAll()).hasSize(teachersBefore);
        assertThat(aliasRepository.findAll()).hasSize(aliasesBefore);
    }
}
