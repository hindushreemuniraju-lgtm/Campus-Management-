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
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportJobJpaRepository;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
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
class IntelligentTimetableMappingIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TimetableImportJobJpaRepository jobRepository;
    @Autowired private TimetableImportEntryJpaRepository importEntryRepository;
    @Autowired private TimetableEntryJpaRepository timetableEntryRepository;

    private String adminId;

    @BeforeEach
    void setupAdmin() {
        adminId = "ADMMP_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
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
    void multiFacultyActivitiesTimingMismatchPolicyAndVisibilityEndToEnd() throws Exception {
        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        // 1. Reject timing as subject name
        mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"BADTIME1\",\"name\":\"09:00-09:55\",\"credits\":3,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isBadRequest());

        // 2. Reject weakening policy for core LECTURE/LAB
        mockMvc.perform(patch("/api/v1/admin/timetables/activity-policies/LECTURE")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"allowWithoutFaculty\":true}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/v1/admin/timetables/activity-policies/LAB")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"allowWithoutFaculty\":true}"))
                .andExpect(status().isBadRequest());

        // 3. Setup academic context
        String deptCode = "MP" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"Mapping Dept\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String yearLabel = "2032-" + UUID.randomUUID().toString().substring(0, 2);
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"" + yearLabel + "\",\"startDate\":\"2032-08-01\",\"endDate\":\"2033-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2032-08-01\",\"endDate\":\"2032-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String roomCode = "M" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String roomId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"" + roomCode + "\",\"roomName\":\"Lab 109\",\"building\":\"Main\",\"roomType\":\"LABORATORY\",\"capacity\":60}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Periods P1 (configured 09:00-10:00 -> will mismatch doc 09:00-09:55), P2 (10:00-10:55), P3 (11:10-12:05)
        int pBase = 700 + (int) (Math.random() * 200);
        String p1Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + pBase + ",\"label\":\"MP1\",\"startTime\":\"09:00\",\"endTime\":\"10:00\",\"periodType\":\"TEACHING\",\"displayOrder\":" + pBase + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String p2Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + (pBase + 1) + ",\"label\":\"MP2\",\"startTime\":\"10:00\",\"endTime\":\"10:55\",\"periodType\":\"TEACHING\",\"displayOrder\":" + (pBase + 1) + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String p3Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + (pBase + 2) + ",\"label\":\"MP3\",\"startTime\":\"11:10\",\"endTime\":\"12:05\",\"periodType\":\"TEACHING\",\"displayOrder\":" + (pBase + 2) + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String labSubId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"MPCSL305\",\"name\":\"DSA Lab\",\"credits\":2,\"subjectType\":\"LABORATORY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String counselSubId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"MPCOUNS\",\"name\":\"Counseling\",\"credits\":0,\"subjectType\":\"ELECTIVE\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String deptActSubId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"MPDEPTACT\",\"name\":\"Department Activity\",\"credits\":0,\"subjectType\":\"ELECTIVE\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String commProjSubId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"MPCOMMPRJ\",\"name\":\"Community Project\",\"credits\":2,\"subjectType\":\"PROJECT\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Register two individual faculty members for "KGJ + KGM"
        String fac1Id = "KGJ" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String fac2Id = "KGM" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        JsonNode t1 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + fac1Id + "\",\"firstName\":\"Kavitha\",\"lastName\":\"Jain\",\"email\":\"" + fac1Id.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919876500111\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Assistant Professor\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        JsonNode t2 = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + fac2Id + "\",\"firstName\":\"Kiran\",\"lastName\":\"Gowda\",\"email\":\"" + fac2Id.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919876500112\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Assistant Professor\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");

        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + fac1Id + "\",\"token\":\"" + t1.path("devActivationToken").asText() + "\",\"newPassword\":\"TeacherPass!2026\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + fac2Id + "\",\"token\":\"" + t2.path("devActivationToken").asText() + "\",\"newPassword\":\"TeacherPass!2026\"}"))
                .andExpect(status().isOk());

        String fa1Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + t1.path("teacherId").asText() + "\",\"subjectId\":\"" + labSubId + "\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String fa2Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + t2.path("teacherId").asText() + "\",\"subjectId\":\"" + labSubId + "\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String usn = "1XX32CS" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        JsonNode st = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/students")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usn + "\",\"firstName\":\"Ananya\",\"lastName\":\"Rao\",\"dateOfBirth\":\"2009-05-11\",\"email\":\"" + usn.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919900110222\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + usn + "\",\"token\":\"" + st.path("devActivationToken").asText() + "\",\"newPassword\":\"StudentPass!2026\"}"))
                .andExpect(status().isOk());

        // 4. Create an import job mirroring the real college timetable patterns (no OCR repeat)
        Instant now = Instant.now();
        UUID jobId = UUID.randomUUID();
        TimetableImportJobEntity job = new TimetableImportJobEntity(
                jobId, "real_patterns.jpeg", "image/jpeg", ImportSourceFormat.JPEG, 4096L, "sha256test",
                null, 1, null, UUID.fromString(yearId), UUID.fromString(deptId), UUID.fromString(semId),
                UUID.fromString(secId), LocalDate.of(2032, 8, 1), LocalDate.of(2032, 12, 20),
                ImportJobStatus.REVIEW_REQUIRED, adminId, now, now.plusSeconds(3600)
        );
        job.setExtractionMethod("IMAGE_OCR");
        jobRepository.save(job);

        // Entry 0: Timing mismatch slot (MP1 doc 09:00-09:55 vs DB 09:00-10:00) + multi-faculty "KGJ + KGM" 2-period lab!
        TimetableImportEntryEntity labEntry = new TimetableImportEntryEntity(
                UUID.randomUUID(), jobId, 0, 1, ImportMatchStatus.MISSING_REQUIRED, now
        );
        labEntry.setDayOfWeek(DayOfWeek.MONDAY);
        labEntry.setRawPeriodText("P" + pBase);
        labEntry.setPeriodId(UUID.fromString(p1Id));
        labEntry.setRawTimeText("09:00-10:55");
        labEntry.setStartTime(LocalTime.of(9, 0));
        labEntry.setEndTime(LocalTime.of(10, 50)); // mismatch vs 10:55 end of MP2!
        labEntry.setRawSubjectText("MPCSL305");
        labEntry.setRawFacultyText("KGJ + KGM");
        labEntry.setRawRoomText(roomCode);
        labEntry.setClassType(ClassType.LAB);
        labEntry.setSpanPeriods(2);
        importEntryRepository.save(labEntry);

        // Entry 1: Unmatched subject whose timing is in rawTimeText (verify secondaryHint NEVER leaks timing!)
        TimetableImportEntryEntity unknownSubj = new TimetableImportEntryEntity(
                UUID.randomUUID(), jobId, 1, 1, ImportMatchStatus.UNRECOGNIZED, now
        );
        unknownSubj.setDayOfWeek(DayOfWeek.TUESDAY);
        unknownSubj.setRawPeriodText("P" + (pBase + 2));
        unknownSubj.setPeriodId(UUID.fromString(p3Id));
        unknownSubj.setRawTimeText("11:10-12:05");
        unknownSubj.setStartTime(LocalTime.of(11, 10));
        unknownSubj.setEndTime(LocalTime.of(12, 5));
        unknownSubj.setRawSubjectText("COUNSELING");
        unknownSubj.setRawRoomText(roomCode);
        unknownSubj.setClassType(ClassType.COUNSELING);
        importEntryRepository.save(unknownSubj);

        // Entry 2: Department activity (span=2, no faculty)
        TimetableImportEntryEntity deptAct = new TimetableImportEntryEntity(
                UUID.randomUUID(), jobId, 2, 1, ImportMatchStatus.UNRECOGNIZED, now
        );
        deptAct.setDayOfWeek(DayOfWeek.THURSDAY);
        deptAct.setRawPeriodText("P" + (pBase + 1));
        deptAct.setPeriodId(UUID.fromString(p2Id));
        deptAct.setRawTimeText("10:00-12:05");
        deptAct.setStartTime(LocalTime.of(10, 0));
        deptAct.setEndTime(LocalTime.of(12, 5));
        deptAct.setRawSubjectText("DEPT ACTVITY");
        deptAct.setRawRoomText(roomCode);
        deptAct.setClassType(ClassType.DEPARTMENT_ACTIVITY);
        deptAct.setSpanPeriods(2);
        importEntryRepository.save(deptAct);

        // Entry 3: Community project (span=1, no faculty)
        TimetableImportEntryEntity commProj = new TimetableImportEntryEntity(
                UUID.randomUUID(), jobId, 3, 1, ImportMatchStatus.UNRECOGNIZED, now
        );
        commProj.setDayOfWeek(DayOfWeek.SATURDAY);
        commProj.setRawPeriodText("P" + (pBase + 2));
        commProj.setPeriodId(UUID.fromString(p3Id));
        commProj.setRawTimeText("11:10-12:05");
        commProj.setStartTime(LocalTime.of(11, 10));
        commProj.setEndTime(LocalTime.of(12, 5));
        commProj.setRawSubjectText("Community Project");
        commProj.setRawRoomText(roomCode);
        commProj.setClassType(ClassType.COMMUNITY_PROJECT);
        importEntryRepository.save(commProj);

        // 5. Inspect job detail -> verify individual "+" faculty items, NO timing in subject secondaryHint, and timing mismatch detected!
        JsonNode detailRes = objectMapper.readTree(mockMvc.perform(get("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId)
                        .session(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("resolutionSummary");

        List<String> missingFacLabels = new java.util.ArrayList<>();
        detailRes.path("missingFaculty").forEach(n -> missingFacLabels.add(n.path("rawValue").asText()));
        assertThat(missingFacLabels).contains("KGJ", "KGM");
        assertThat(missingFacLabels).noneMatch(l -> l.contains("+"));

        detailRes.path("missingSubjects").forEach(n ->
                assertThat(n.path("secondaryHint").asText("")).doesNotContain("11:10-12:05").doesNotContain("09:00"));

        assertThat(detailRes.path("periodTimingMismatches").size()).isGreaterThanOrEqualTo(1);

        // 6. Reject LAB without faculty even with confirmNoFaculty=true
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/bulk-resolve")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"FACULTY_EXEMPT\",\"rawValue\":\"MPCSL305\",\"saveAlias\":false,\"confirmNoFaculty\":true}"))
                .andExpect(status().isConflict());

        // 7. Resolve ALL missing items + timing mismatch + confirmed activities via bulk-resolve-all WITHOUT re-running OCR
        String bulkAllPayload = """
                {
                  "resolutions": [
                    {"category": "SUBJECT", "rawValue": "MPCSL305", "targetId": "%s", "saveAlias": false},
                    {"category": "SUBJECT", "rawValue": "COUNSELING", "targetId": "%s", "saveAlias": false},
                    {"category": "SUBJECT", "rawValue": "DEPT ACTVITY", "targetId": "%s", "saveAlias": false},
                    {"category": "SUBJECT", "rawValue": "Community Project", "targetId": "%s", "saveAlias": false},
                    {"category": "FACULTY", "rawValue": "KGJ", "targetId": "%s", "saveAlias": true},
                    {"category": "FACULTY", "rawValue": "KGM", "targetId": "%s", "saveAlias": true},
                    {"category": "CLASSROOM", "rawValue": "%s", "targetId": "%s", "saveAlias": false}
                  ],
                  "periodResolutions": [
                    {"periodId": "%s", "action": "KEEP_CONFIGURED", "affectedEntryIds": ["%s"]}
                  ],
                  "confirmNoFacultyEntryIds": ["%s", "%s", "%s"]
                }
                """.formatted(
                labSubId, counselSubId, deptActSubId, commProjSubId,
                fa1Id, fa2Id,
                roomCode, roomId,
                p1Id, labEntry.getId(),
                unknownSubj.getId(), deptAct.getId(), commProj.getId()
        );

        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/bulk-resolve-all")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(bulkAllPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.job.jobStatus").value("READY_TO_PUBLISH"));

        // 8. Publish the resolved timetable
        String publishedId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/publish")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Verify multi-period block timing preserved on materialized entries
        var labRows = timetableEntryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(UUID.fromString(publishedId))
                .stream().filter(e -> e.getDayOfWeek() == DayOfWeek.MONDAY).toList();
        assertThat(labRows).hasSize(2);
        assertThat(labRows.get(0).getBlockStartTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(labRows.get(0).getBlockEndTime()).isEqualTo(LocalTime.of(10, 55));
        assertThat(labRows.get(0).getSpanGroupId()).isNotNull().isEqualTo(labRows.get(1).getSpanGroupId());

        // 9. Verify student AND BOTH co-faculty see the published schedule!
        MockHttpSession student = login(usn, "StudentPass!2026");
        MockHttpSession faculty1 = login(fac1Id, "TeacherPass!2026");
        MockHttpSession faculty2 = login(fac2Id, "TeacherPass!2026");

        MvcResult stView = mockMvc.perform(get("/api/v1/student/timetable?weekStart=2032-08-02").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.published").value(true))
                .andReturn();
        String stBody = stView.getResponse().getContentAsString();
        assertThat(stBody).contains("MPCSL305", "COUNSELING", "DEPARTMENT_ACTIVITY", "COMMUNITY_PROJECT");

        mockMvc.perform(get("/api/v1/teacher/timetable?weekStart=2032-08-02").session(faculty1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slots[0].subjectCode").value("MPCSL305"));
        mockMvc.perform(get("/api/v1/teacher/timetable?weekStart=2032-08-02").session(faculty2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slots[0].subjectCode").value("MPCSL305"));
    }
}
