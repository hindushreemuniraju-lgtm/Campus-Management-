package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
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

/**
 * Verifies consistent full-context (subject, section, academic year, effective dates, active status)
 * validation across Auto Resolve, revalidation, and publication for multi-subject and joint-faculty slots.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class MultiSubjectJointFacultyValidationTest {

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
        adminId = "ADMMF_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN)
                .orElseGet(() -> roleRepository.save(new RoleEntity(UUID.randomUUID(), UserRole.ADMIN)));
        userRepository.save(new UserEntity(
                UUID.randomUUID(), adminId, passwordEncoder.encode("StrongAdminPass!2026"),
                AccountStatus.ACTIVE, false, null, null, Set.of(adminRole)
        ));
    }

    private MockHttpSession login() throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + adminId + "\",\"password\":\"StrongAdminPass!2026\"}"))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    private JsonNode postData(MockHttpSession admin, String url, String json) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post(url).session(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .path("data");
    }

    @Test
    void detectsAndBlocksMismatchedMultiSubjectJointFacultyThenPublishesAfterRepair() throws Exception {
        MockHttpSession admin = login();

        String deptId = postData(admin, "/api/v1/admin/departments", "{\"code\":\"CSMF\",\"name\":\"CSE Multi\"}").path("id").asText();
        String yearId = postData(admin, "/api/v1/admin/academic-years", "{\"yearLabel\":\"2026-27\",\"startDate\":\"2026-08-01\",\"endDate\":\"2027-05-31\"}").path("id").asText();
        String semId = postData(admin, "/api/v1/admin/semesters", "{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2026-08-01\",\"endDate\":\"2026-12-31\"}").path("id").asText();
        String secId = postData(admin, "/api/v1/admin/sections", "{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}").path("id").asText();
        String roomId = postData(admin, "/api/v1/admin/classrooms", "{\"roomCode\":\"109\",\"roomName\":\"Room 109\",\"building\":\"Main\",\"roomType\":\"CLASSROOM\",\"capacity\":60}").path("id").asText();

        String p1 = postData(admin, "/api/v1/admin/periods", "{\"periodNumber\":1,\"label\":\"P1\",\"startTime\":\"09:00\",\"endTime\":\"09:55\",\"periodType\":\"TEACHING\",\"displayOrder\":1}").path("id").asText();
        String p2 = postData(admin, "/api/v1/admin/periods", "{\"periodNumber\":2,\"label\":\"P2\",\"startTime\":\"09:55\",\"endTime\":\"10:50\",\"periodType\":\"TEACHING\",\"displayOrder\":2}").path("id").asText();
        postData(admin, "/api/v1/admin/periods", "{\"periodNumber\":3,\"label\":\"P3\",\"startTime\":\"11:10\",\"endTime\":\"12:05\",\"periodType\":\"TEACHING\",\"displayOrder\":3}");
        postData(admin, "/api/v1/admin/periods", "{\"periodNumber\":4,\"label\":\"P4\",\"startTime\":\"12:05\",\"endTime\":\"13:00\",\"periodType\":\"TEACHING\",\"displayOrder\":4}");
        String p5 = postData(admin, "/api/v1/admin/periods", "{\"periodNumber\":5,\"label\":\"P5\",\"startTime\":\"14:00\",\"endTime\":\"14:55\",\"periodType\":\"TEACHING\",\"displayOrder\":5}").path("id").asText();
        postData(admin, "/api/v1/admin/periods", "{\"periodNumber\":6,\"label\":\"P6\",\"startTime\":\"14:55\",\"endTime\":\"15:50\",\"periodType\":\"TEACHING\",\"displayOrder\":6}");
        postData(admin, "/api/v1/admin/periods", "{\"periodNumber\":7,\"label\":\"P7\",\"startTime\":\"15:50\",\"endTime\":\"16:45\",\"periodType\":\"TEACHING\",\"displayOrder\":7}");

        String sub305 = postData(admin, "/api/v1/admin/subjects", "{\"code\":\"1BCS305\",\"name\":\"Data Structures\",\"credits\":4,\"subjectType\":\"THEORY\"}").path("id").asText();
        String subL306 = postData(admin, "/api/v1/admin/subjects", "{\"code\":\"1BCSL306\",\"name\":\"DS Lab\",\"credits\":2,\"subjectType\":\"LABORATORY\"}").path("id").asText();
        String subP308 = postData(admin, "/api/v1/admin/subjects", "{\"code\":\"1BCP308\",\"name\":\"Community Project\",\"credits\":2,\"subjectType\":\"PROJECT\"}").path("id").asText();

        String fac907 = postData(admin, "/api/v1/admin/teachers", "{\"facultyId\":\"FAC907\",\"firstName\":\"Kavyashree\",\"lastName\":\"G J\",\"email\":\"kgj@test.edu\",\"mobileNumber\":\"+919000600001\",\"departmentCode\":\"CSMF\",\"designation\":\"Asst Prof\"}").path("teacherId").asText();
        String fac908 = postData(admin, "/api/v1/admin/teachers", "{\"facultyId\":\"FAC908\",\"firstName\":\"Kiran\",\"lastName\":\"G M\",\"email\":\"kgm@test.edu\",\"mobileNumber\":\"+919000600002\",\"departmentCode\":\"CSMF\",\"designation\":\"Asst Prof\"}").path("teacherId").asText();
        String fac911 = postData(admin, "/api/v1/admin/teachers", "{\"facultyId\":\"FAC911\",\"firstName\":\"Rajeswari\",\"lastName\":\"R\",\"email\":\"rr@test.edu\",\"mobileNumber\":\"+919000600003\",\"departmentCode\":\"CSMF\",\"designation\":\"Prof\"}").path("teacherId").asText();

        String fa907_305 = postData(admin, "/api/v1/admin/faculty-assignments", "{\"teacherId\":\"" + fac907 + "\",\"subjectId\":\"" + sub305 + "\",\"sectionId\":\"" + secId + "\"}").path("id").asText();
        String fa908_305 = postData(admin, "/api/v1/admin/faculty-assignments", "{\"teacherId\":\"" + fac908 + "\",\"subjectId\":\"" + sub305 + "\",\"sectionId\":\"" + secId + "\"}").path("id").asText();
        String fa907_L306 = postData(admin, "/api/v1/admin/faculty-assignments", "{\"teacherId\":\"" + fac907 + "\",\"subjectId\":\"" + subL306 + "\",\"sectionId\":\"" + secId + "\"}").path("id").asText();
        String fa908_L306 = postData(admin, "/api/v1/admin/faculty-assignments", "{\"teacherId\":\"" + fac908 + "\",\"subjectId\":\"" + subL306 + "\",\"sectionId\":\"" + secId + "\"}").path("id").asText();
        String fa911_P308 = postData(admin, "/api/v1/admin/faculty-assignments", "{\"teacherId\":\"" + fac911 + "\",\"subjectId\":\"" + subP308 + "\",\"sectionId\":\"" + secId + "\"}").path("id").asText();
        String fa907_P308 = postData(admin, "/api/v1/admin/faculty-assignments", "{\"teacherId\":\"" + fac907 + "\",\"subjectId\":\"" + subP308 + "\",\"sectionId\":\"" + secId + "\"}").path("id").asText();

        Instant now = Instant.now();
        UUID jobId = UUID.randomUUID();
        jobRepository.save(new TimetableImportJobEntity(
                jobId, "multi.csv", "text/csv", ImportSourceFormat.CSV, 50, "hash",
                null, 1, null, UUID.fromString(yearId), UUID.fromString(deptId),
                UUID.fromString(semId), UUID.fromString(secId),
                LocalDate.of(2026, 9, 8), LocalDate.of(2027, 5, 31),
                ImportJobStatus.READY_TO_PUBLISH, adminId, now, now.plusSeconds(3600)));

        // Entry 1: TUESDAY P2-P4 (1BCSL306) — CORRUPTED with FAC907->1BCS305 and FAC908->1BCS305
        TimetableImportEntryEntity lab = new TimetableImportEntryEntity(
                UUID.randomUUID(), jobId, 0, 1, ImportMatchStatus.EXACT_MATCH, now);
        lab.setDayOfWeek(DayOfWeek.TUESDAY); lab.setRawPeriodText("P2");
        lab.setPeriodId(UUID.fromString(p2)); lab.setSpanPeriods(3);
        lab.setStartTime(LocalTime.of(9, 55)); lab.setEndTime(LocalTime.of(13, 0));
        lab.setSubjectId(UUID.fromString(subL306)); lab.setRawSubjectText("1BCSL306");
        lab.setRawFacultyText("FAC907 + FAC908");
        lab.setFacultyAssignmentId(UUID.fromString(fa907_305));
        lab.setAdditionalFacultyAssignmentIdsJson("[\"" + fa908_305 + "\"]");
        lab.setClassroomId(UUID.fromString(roomId)); lab.setClassType(ClassType.LAB);
        lab.setResolvedByAdmin(true);
        entryRepository.save(lab);

        // Entry 2: SATURDAY P5-P7 (1BCP308) — CORRUPTED with duplicate FAC907 (wrong 1BCS305 primary + right extras)
        TimetableImportEntryEntity proj = new TimetableImportEntryEntity(
                UUID.randomUUID(), jobId, 1, 1, ImportMatchStatus.EXACT_MATCH, now);
        proj.setDayOfWeek(DayOfWeek.SATURDAY); proj.setRawPeriodText("P5");
        proj.setPeriodId(UUID.fromString(p5)); proj.setSpanPeriods(3);
        proj.setStartTime(LocalTime.of(14, 0)); proj.setEndTime(LocalTime.of(16, 45));
        proj.setSubjectId(UUID.fromString(subP308)); proj.setRawSubjectText("1BCP308");
        proj.setRawFacultyText("FAC911 + FAC907");
        proj.setFacultyAssignmentId(UUID.fromString(fa907_305));
        proj.setAdditionalFacultyAssignmentIdsJson("[\"" + fa911_P308 + "\",\"" + fa907_P308 + "\"]");
        proj.setClassroomId(UUID.fromString(roomId)); proj.setClassType(ClassType.COMMUNITY_PROJECT);
        proj.setResolvedByAdmin(true);
        entryRepository.save(proj);

        // Entry 3: MONDAY P1 (1BCS305) — VALID single-faculty slot
        TimetableImportEntryEntity theory = new TimetableImportEntryEntity(
                UUID.randomUUID(), jobId, 2, 1, ImportMatchStatus.EXACT_MATCH, now);
        theory.setDayOfWeek(DayOfWeek.MONDAY); theory.setRawPeriodText("P1");
        theory.setPeriodId(UUID.fromString(p1)); theory.setSpanPeriods(1);
        theory.setStartTime(LocalTime.of(9, 0)); theory.setEndTime(LocalTime.of(9, 55));
        theory.setSubjectId(UUID.fromString(sub305)); theory.setRawSubjectText("1BCS305");
        theory.setRawFacultyText("FAC907");
        theory.setFacultyAssignmentId(UUID.fromString(fa907_305));
        theory.setClassroomId(UUID.fromString(roomId)); theory.setClassType(ClassType.LECTURE);
        theory.setResolvedByAdmin(true);
        entryRepository.save(theory);

        // 1. Auto Resolve MUST detect mismatched assignments (NEVER 0 blockers!) with exact day/period/subject/faculty
        JsonNode arPreview = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/auto-resolve/preview")
                                .session(admin).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        String blockersText = arPreview.path("blockers").toString();
        assertThat(blockersText)
                .contains("TUESDAY P2 (1BCSL306)")
                .contains("FAC907")
                .contains("1BCS305")
                .contains("SATURDAY P5 (1BCP308)");

        // 2. Publish MUST fail with exact day/period/subject/faculty message (never bypass validation!)
        String pubErr = mockMvc.perform(
                        post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/publish")
                                .session(admin).with(csrf()))
                .andExpect(status().isConflict())
                .andReturn().getResponse().getContentAsString();
        assertThat(pubErr)
                .contains("TUESDAY P2 (1BCSL306)")
                .contains("FAC907")
                .contains("1BCS305")
                .contains("1BCSL306");

        // 3. Revalidate MUST flag both corrupted entries as CONFLICT -> REVIEW_REQUIRED
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/revalidate")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.job.jobStatus").value("REVIEW_REQUIRED"));

        // 4. Bulk-resolving FAC907 with 1BCS305 MUST NOT attach it to 1BCSL306 or 1BCP308
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/bulk-resolve")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"FACULTY\",\"rawValue\":\"FAC907\",\"targetId\":\"" + fa907_305 + "\",\"saveAlias\":false}"))
                .andExpect(status().isOk());
        assertThat(entryRepository.findById(lab.getId()).orElseThrow().getFacultyAssignmentId())
                .isEqualTo(UUID.fromString(fa907_305)); // untouched by mismatched bulk resolve

        // 5. Repair both entries with exact subject-specific assignments & publish cleanly!
        TimetableImportEntryEntity repairedLab = entryRepository.findById(lab.getId()).orElseThrow();
        repairedLab.setFacultyAssignmentId(UUID.fromString(fa907_L306));
        repairedLab.setAdditionalFacultyAssignmentIdsJson("[\"" + fa908_L306 + "\"]");
        repairedLab.setMatchStatus(ImportMatchStatus.EXACT_MATCH);
        entryRepository.save(repairedLab);

        TimetableImportEntryEntity repairedProj = entryRepository.findById(proj.getId()).orElseThrow();
        repairedProj.setFacultyAssignmentId(UUID.fromString(fa911_P308));
        repairedProj.setAdditionalFacultyAssignmentIdsJson("[\"" + fa907_P308 + "\"]");
        repairedProj.setMatchStatus(ImportMatchStatus.EXACT_MATCH);
        entryRepository.save(repairedProj);

        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/revalidate")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.job.jobStatus").value("READY_TO_PUBLISH"));

        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/publish")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.effectiveFrom").value("2026-09-08"))
                .andExpect(jsonPath("$.data.effectiveTo").value("2027-05-31"));
    }
}
