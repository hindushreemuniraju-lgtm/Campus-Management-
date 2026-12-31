package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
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
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.subject.persistence.repository.SubjectJpaRepository;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.domain.TimetableAliasType;
import com.smartcampus.timetable.persistence.entity.TimetableAliasEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableAliasJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportJobJpaRepository;
import com.smartcampus.timetable.service.importer.SecureTimetableFileService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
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
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AutoResolveTimetableIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private SubjectJpaRepository subjectRepository;
    @Autowired private TeacherJpaRepository teacherRepository;
    @Autowired private FacultyAssignmentJpaRepository assignmentRepository;
    @Autowired private PeriodConfigurationJpaRepository periodRepository;
    @Autowired private TimetableAliasJpaRepository aliasRepository;
    @Autowired private TimetableImportJobJpaRepository jobRepository;
    @Autowired private TimetableImportEntryJpaRepository entryRepository;
    @Autowired private SecureTimetableFileService fileService;

    private String adminId;

    @BeforeEach
    void setupAdmin() {
        adminId = "ADMAR_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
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
    @Order(1)
    void autoResolveRealCollegeTimetableEndToEndWithFac901To912() throws Exception {
        Path sample = Path.of(System.getenv("TEMP"), "smartcampus-timetable-imports", "680de7ce-1bc4-40a3-8a69-522edc64cc4c.jpeg");
        if (!Files.exists(sample)) {
            sample = Path.of(System.getProperty("user.home"), "Downloads", "WhatsApp Image 2026-12-24 at 9.57.40 AM.jpeg");
        }
        assumeTrue(Files.exists(sample), "Real college timetable JPEG not present; skipping E2E Auto Resolve test");

        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"CSE\",\"name\":\"Computer Science & Engineering\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"2026-27\",\"startDate\":\"2026-08-01\",\"endDate\":\"2027-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2026-08-01\",\"endDate\":\"2026-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"109\",\"roomName\":\"Room 109\",\"building\":\"Main Block\",\"roomType\":\"CLASSROOM\",\"capacity\":60}"))
                .andExpect(status().isCreated());
        // Mirror live DB: Period 1 shifted 03:30-04:30, P2..P7 + breaks missing
        mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":1,\"label\":\"Period 1\",\"startTime\":\"03:30\",\"endTime\":\"04:30\",\"periodType\":\"TEACHING\",\"displayOrder\":1}"))
                .andExpect(status().isCreated());

        // Mirror live DB legacy subject with period timing as name + stale alias label
        UUID s301Id = UUID.randomUUID();
        subjectRepository.save(new SubjectEntity(s301Id, new SubjectCode("1BCS301"), "09:00-09:55", (short) 4, SubjectType.THEORY, true));
        aliasRepository.save(new TimetableAliasEntity(
                UUID.randomUUID(), TimetableAliasType.SUBJECT, "1BCS301", "1BCS301",
                s301Id, "1BCS301 - 09:00-09:55", UUID.fromString(deptId), adminId, Instant.now()));

        // Seed fictional FAC901-FAC912 matching live DB
        List<String[]> faculty = List.of(
                new String[]{"FAC901", "Ayesha", "Khanam"},
                new String[]{"FAC902", "Chethan", "M S"},
                new String[]{"FAC903", "Prathibha", "T S"},
                new String[]{"FAC904", "Sneha", "S R"},
                new String[]{"FAC905", "Rashmi", "N"},
                new String[]{"FAC906", "Mamatha", "L"},
                new String[]{"FAC907", "Kavyashree", "G J"},
                new String[]{"FAC908", "Kiran", "G M"},
                new String[]{"FAC909", "Suthan", "R"},
                new String[]{"FAC910", "Pushpa", "D"},
                new String[]{"FAC911", "Rajeswari", "R"},
                new String[]{"FAC912", "Renuka", "Prasad"}
        );
        for (String[] f : faculty) {
            mockMvc.perform(post("/api/v1/admin/teachers")
                            .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"facultyId\":\"" + f[0] + "\",\"firstName\":\"" + f[1] + "\",\"lastName\":\"" + f[2]
                                    + "\",\"email\":\"" + f[0].toLowerCase() + "@example.com\",\"mobileNumber\":\"+91900030" + f[0].substring(3)
                                    + "\",\"departmentCode\":\"CSE\",\"designation\":\"Assistant Professor\"}"))
                    .andExpect(status().isCreated());
        }
        int teacherCountBefore = teacherRepository.findAll().size();

        // Store the real JPEG just like an existing uploaded job with shifted UTC local time
        byte[] bytes = Files.readAllBytes(sample);
        var stored = fileService.validateAndStore(new MockMultipartFile("file", "college.jpeg", "image/jpeg", bytes));
        Instant now = Instant.now();
        UUID jobId = UUID.randomUUID();
        TimetableImportJobEntity job = new TimetableImportJobEntity(
                jobId, "college.jpeg", "image/jpeg", ImportSourceFormat.JPEG, stored.sizeBytes(), stored.sha256Hex(),
                stored.tempStorageKey(), 1, null, UUID.fromString(yearId), UUID.fromString(deptId),
                UUID.fromString(semId), UUID.fromString(secId), LocalDate.of(2026, 8, 1), LocalDate.of(2027, 5, 31),
                ImportJobStatus.REVIEW_REQUIRED, adminId, now, now.plusSeconds(3600)
        );
        job.setExtractionMethod("IMAGE_OCR");
        jobRepository.save(job);

        // Seed one stale UTC-shifted entry (forces re-extraction in place)
        TimetableImportEntryEntity stale = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 0, 1, ImportMatchStatus.SUGGESTED_MATCH, now);
        stale.setDayOfWeek(DayOfWeek.MONDAY);
        stale.setRawPeriodText("P1");
        stale.setRawTimeText("09:00-09:55");
        stale.setStartTime(LocalTime.of(3, 30));
        stale.setEndTime(LocalTime.of(4, 25));
        stale.setRawSubjectText("1BCS301");
        stale.setRawFacultyText("Mrs. Ayesha Khanam");
        stale.setRawRoomText("109");
        stale.setClassType(ClassType.LECTURE);
        entryRepository.save(stale);

        // 1. Preview Auto Resolve
        JsonNode preview = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/auto-resolve/preview")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(preview.path("sourceDocumentRead").asBoolean()).isTrue();
        assertThat(preview.path("legendDetected").asBoolean()).isTrue();
        assertThat(preview.path("campusTimezone").asText()).isEqualTo("Asia/Kolkata");
        assertThat(preview.path("headerPeriodCount").asInt()).isEqualTo(9); // 7 teaching + 2 breaks

        // 2. Apply Auto Resolve atomically
        String applyRes = mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/auto-resolve/apply")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applySubjectFixes\":true,\"applyMissingSubjects\":true,\"applyPeriods\":true,\"applyPeriodUpdates\":true,\"applyClassrooms\":true,\"applyAssignments\":true,\"applyEntryCorrections\":true,\"confirmPermittedActivitiesWithoutFaculty\":true,\"confirmActivitySubjects\":true,\"confirmInitialOrderMatches\":true,\"updateStaleAliasLabels\":true}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode applied = objectMapper.readTree(applyRes).path("data");

        // Zero fake teachers created
        assertThat(teacherRepository.findAll()).hasSize(teacherCountBefore);
        assertThat(aliasRepository.findAll()).noneMatch(a -> a.getAliasText().toLowerCase().contains("missing faculty")
                || a.getAliasText().toLowerCase().contains("no faculty"));

        // 1BCS301 name fixed from legend & stale alias target_label refreshed
        SubjectEntity fixed301 = subjectRepository.findById(s301Id).orElseThrow();
        assertThat(fixed301.getName()).containsIgnoringCase("Probability");
        assertThat(aliasRepository.findAll().stream()
                .filter(a -> a.getAliasType() == TimetableAliasType.SUBJECT && a.getAliasText().equals("1BCS301"))
                .findFirst().orElseThrow().getTargetLabel()).doesNotContain("09:00-09:55");

        // Asia/Kolkata local time preserved in DB (Period 1 is 09:00-09:55, NOT 03:30-04:25!)
        var p1 = periodRepository.findByPeriodNumber(1).orElseThrow();
        assertThat(p1.getStartTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(p1.getEndTime()).isEqualTo(LocalTime.of(9, 55));
        assertThat(periodRepository.findAll().size()).isEqualTo(9); // 7 teaching + 2 breaks

        // Joint co-faculty assignments created (no duplicates on repeat apply!)
        int assignCount1 = assignmentRepository.findBySectionIdAndActiveTrue(UUID.fromString(secId)).size();
        assertThat(assignCount1).isGreaterThanOrEqualTo(10);
        System.out.println("AUTO_RESOLVE_APPLIED=" + applied.toString().substring(0, Math.min(400, applied.toString().length())));
        System.out.println("REMAINING_BLOCKERS=" + applied.path("remainingBlockers"));

        // Re-applying is idempotent
        mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/auto-resolve/apply")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applySubjectFixes\":true,\"applyMissingSubjects\":true,\"applyPeriods\":true,\"applyPeriodUpdates\":true,\"applyClassrooms\":true,\"applyAssignments\":true,\"applyEntryCorrections\":false,\"confirmPermittedActivitiesWithoutFaculty\":true,\"confirmActivitySubjects\":true,\"confirmInitialOrderMatches\":true,\"updateStaleAliasLabels\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignmentsCreated").value(0));
        assertThat(assignmentRepository.findBySectionIdAndActiveTrue(UUID.fromString(secId))).hasSize(assignCount1);

        // Verify job entries have local Asia/Kolkata times (not 03:30), ZERO blockers, READY_TO_PUBLISH, and PUBLISHES cleanly!
        var savedEntries = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        assertThat(savedEntries.stream().filter(e -> !e.isBreakSlot() && "P1".equals(e.getRawPeriodText()))
                .allMatch(e -> LocalTime.of(9, 0).equals(e.getStartTime()))).isTrue();
        assertThat(applied.path("remainingBlockers")).isEmpty();
        assertThat(applied.path("jobDetail").path("job").path("jobStatus").asText()).isEqualTo("READY_TO_PUBLISH");

        // Publish the resolved timetable WITHOUT bypassing any validation!
        MvcResult pubRes = mockMvc.perform(post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/publish")
                        .session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andReturn();
        String versionId = objectMapper.readTree(pubRes.getResponse().getContentAsString()).path("data").path("id").asText();
        System.out.println("PUBLISHED_VERSION_ID=" + versionId);
    }

    @Test
    @Order(2)
    void freshAnalysisRepairsLiveCorruptedAdminFlaggedJobWhilePreservingValidOverride() throws Exception {
        Path sample = Path.of(System.getenv("TEMP"), "smartcampus-timetable-imports", "680de7ce-1bc4-40a3-8a69-522edc64cc4c.jpeg");
        if (!Files.exists(sample)) {
            sample = Path.of(System.getProperty("user.home"), "Downloads", "WhatsApp Image 2026-12-24 at 9.57.40 AM.jpeg");
        }
        assumeTrue(Files.exists(sample), "Real college timetable JPEG not present; skipping Fresh Analysis test");

        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"CSFA\",\"name\":\"Computer Science Fresh\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"2028-29\",\"startDate\":\"2028-08-01\",\"endDate\":\"2029-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2028-08-01\",\"endDate\":\"2028-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        if (periodRepository.findByPeriodNumber(1).isEmpty()) {
            mockMvc.perform(post("/api/v1/admin/periods")
                            .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"periodNumber\":1,\"label\":\"Period 1\",\"startTime\":\"03:30\",\"endTime\":\"04:25\",\"periodType\":\"TEACHING\",\"displayOrder\":1}"))
                    .andExpect(status().isCreated());
        }
        UUID p1Id = periodRepository.findByPeriodNumber(1).orElseThrow().getId();
        var p1Ent = periodRepository.findById(p1Id).orElseThrow();
        p1Ent.update("Period 1", LocalTime.of(3, 30), LocalTime.of(4, 25), com.smartcampus.timetable.domain.PeriodType.TEACHING, 1, true);
        periodRepository.save(p1Ent);

        UUID s304Id = subjectRepository.findAll().stream()
                .filter(s -> s.getCode().value().equals("1BCS304")).map(SubjectEntity::getId).findFirst()
                .orElseGet(() -> subjectRepository.save(new SubjectEntity(
                        UUID.randomUUID(), new SubjectCode("1BCS304"), "os", (short) 4, SubjectType.THEORY, true)).getId());
        SubjectEntity s304 = subjectRepository.findById(s304Id).orElseThrow();
        s304.setName("os");
        subjectRepository.save(s304);

        List<String[]> faculty = List.of(
                new String[]{"FAC901", "Ayesha", "Khanam"},
                new String[]{"FAC902", "Chethan", "M S"},
                new String[]{"FAC903", "Prathibha", "T S"},
                new String[]{"FAC904", "Sneha", "S R"},
                new String[]{"FAC905", "Rashmi", "N"},
                new String[]{"FAC906", "Mamatha", "L"},
                new String[]{"FAC907", "Kavyashree", "G J"},
                new String[]{"FAC908", "Kiran", "G M"},
                new String[]{"FAC909", "Suthan", "R"},
                new String[]{"FAC910", "Pushpa", "D"},
                new String[]{"FAC911", "Rajeswari", "R"},
                new String[]{"FAC912", "Renuka", "Prasad"}
        );
        for (String[] f : faculty) {
            boolean exists = teacherRepository.findAll().stream().anyMatch(t -> t.getFacultyId().value().equals(f[0]));
            if (!exists) {
                mockMvc.perform(post("/api/v1/admin/teachers")
                                .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                                .content("{\"facultyId\":\"" + f[0] + "\",\"firstName\":\"" + f[1] + "\",\"lastName\":\"" + f[2]
                                        + "\",\"email\":\"" + f[0].toLowerCase() + ".fa@example.com\",\"mobileNumber\":\"+91900040" + f[0].substring(3)
                                        + "\",\"departmentCode\":\"CSFA\",\"designation\":\"Assistant Professor\"}"))
                        .andExpect(status().isCreated());
            }
        }

        byte[] bytes = Files.readAllBytes(sample);
        var stored = fileService.validateAndStore(new MockMultipartFile("file", "live_copy.jpeg", "image/jpeg", bytes));
        Instant now = Instant.now();
        UUID jobId = UUID.randomUUID();
        TimetableImportJobEntity job = new TimetableImportJobEntity(
                jobId, "live_copy.jpeg", "image/jpeg", ImportSourceFormat.JPEG, stored.sizeBytes(), stored.sha256Hex(),
                stored.tempStorageKey(), 1, null, UUID.fromString(yearId), UUID.fromString(deptId),
                UUID.fromString(semId), UUID.fromString(secId), LocalDate.of(2028, 8, 1), LocalDate.of(2029, 5, 31),
                ImportJobStatus.REVIEW_REQUIRED, adminId, now, now.plusSeconds(3600)
        );
        job.setExtractionMethod("IMAGE_OCR");
        jobRepository.save(job);

        // Mirror exact live f20daae9-... corrupted admin-flagged rows (shifted 03:30-04:25 + Mon P1/P2 CONFLICT)
        TimetableImportEntryEntity monP1 = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 0, 1, ImportMatchStatus.EXACT_MATCH, now);
        monP1.setDayOfWeek(DayOfWeek.MONDAY); monP1.setRawPeriodText("P1"); monP1.setRawTimeText("09:00-09:55");
        monP1.setStartTime(LocalTime.of(3, 30)); monP1.setEndTime(LocalTime.of(4, 25)); monP1.setPeriodId(p1Id);
        monP1.setRawSubjectText("1BCS301"); monP1.setRawFacultyText("Mrs. Ayesha Khanam"); monP1.setResolvedByAdmin(true);
        entryRepository.save(monP1);

        TimetableImportEntryEntity monP2 = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 1, 1, ImportMatchStatus.CONFLICT, now);
        monP2.setDayOfWeek(DayOfWeek.MONDAY); monP2.setRawPeriodText("P2"); monP2.setRawTimeText("09:55-10:50");
        monP2.setStartTime(LocalTime.of(3, 30)); monP2.setEndTime(LocalTime.of(4, 25)); monP2.setPeriodId(p1Id);
        monP2.setRawSubjectText("1BCS305"); monP2.setRawFacultyText("Mrs. Mamatha L"); monP2.setResolvedByAdmin(true);
        entryRepository.save(monP2);

        TimetableImportEntryEntity tueDsLab = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 2, 1, ImportMatchStatus.MISSING_REQUIRED, now);
        tueDsLab.setDayOfWeek(DayOfWeek.TUESDAY); tueDsLab.setRawPeriodText("P2"); tueDsLab.setRawTimeText("09:55-12:05");
        tueDsLab.setStartTime(LocalTime.of(4, 25)); tueDsLab.setEndTime(LocalTime.of(6, 35)); tueDsLab.setSpanPeriods(4);
        tueDsLab.setRawSubjectText("1BCS305"); tueDsLab.setRawFacultyText("KGJ + KGM");
        entryRepository.save(tueDsLab);

        // One genuinely valid admin override (real DB IDs, non-conflicting, local time, matches document)
        UUID p2Id = periodRepository.findByPeriodNumber(2).orElseThrow().getId();
        UUID s303Id = subjectRepository.findAll().stream()
                .filter(s -> s.getCode().value().equals("1BCS303")).map(SubjectEntity::getId).findFirst().orElseThrow();
        UUID fac904Id = teacherRepository.findAll().stream()
                .filter(t -> t.getFacultyId().value().equals("FAC904")).findFirst().orElseThrow().getId();
        String validAssignId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + fac904Id + "\",\"subjectId\":\"" + s303Id + "\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        UUID room109Id = objectMapper.readTree(mockMvc.perform(get("/api/v1/admin/classrooms?page=0&size=20")
                        .session(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .path("data").path("content").get(0).path("id").asText().transform(UUID::fromString);

        TimetableImportEntryEntity validOverride = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 3, 1, ImportMatchStatus.EXACT_MATCH, now);
        validOverride.setDayOfWeek(DayOfWeek.SATURDAY); validOverride.setRawPeriodText("P2"); validOverride.setRawTimeText("09:55-10:50");
        validOverride.setStartTime(LocalTime.of(9, 55)); validOverride.setEndTime(LocalTime.of(10, 50));
        validOverride.setPeriodId(p2Id); validOverride.setSubjectId(s303Id);
        validOverride.setFacultyAssignmentId(UUID.fromString(validAssignId)); validOverride.setClassroomId(room109Id);
        validOverride.setRawSubjectText("1BCS303"); validOverride.setRawFacultyText("Mrs. Sneha SR");
        validOverride.setRawRoomText("109"); validOverride.setClassType(ClassType.LECTURE); validOverride.setResolvedByAdmin(true);
        entryRepository.save(validOverride);

        // 1. Fresh Analysis Preview MUST run despite resolved_by_admin=true rows!
        JsonNode preview = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/auto-resolve/preview?freshAnalysis=true")
                                .session(admin).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(preview.path("freshAnalysisUsed").asBoolean()).isTrue();
        assertThat(preview.path("structuralCorruptionDetected").asBoolean()).isTrue();
        assertThat(preview.path("staleAdminEntriesToReplace").asInt()).isEqualTo(2);
        assertThat(preview.path("validAdminEntriesPreserved").asInt()).isEqualTo(1);
        assertThat(preview.path("subjects").toString()).contains("Operating Systems");
        assertThat(preview.path("counsellors").toString()).contains("Rashmi N").contains("Mamatha L");

        // 2. Apply Fresh Analysis replacing stale admin rows while preserving valid override
        JsonNode applied = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/auto-resolve/apply")
                                .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                                .content("{\"applySubjectFixes\":true,\"applyMissingSubjects\":true,\"applyPeriods\":true,\"applyPeriodUpdates\":true,\"applyClassrooms\":true,\"applyAssignments\":true,\"applyEntryCorrections\":true,\"confirmPermittedActivitiesWithoutFaculty\":true,\"confirmActivitySubjects\":true,\"confirmInitialOrderMatches\":true,\"updateStaleAliasLabels\":true,\"freshAnalysis\":true,\"replaceStaleAdminEntries\":true}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        // Subject 1BCS304 upgraded from "os" -> "Operating Systems"
        assertThat(subjectRepository.findById(s304Id).orElseThrow().getName()).isEqualTo("Operating Systems");
        // Period 1 repaired to 09:00-09:55 local time
        assertThat(periodRepository.findByPeriodNumber(1).orElseThrow().getStartTime()).isEqualTo(LocalTime.of(9, 0));
        // Valid admin override preserved!
        assertThat(entryRepository.findById(validOverride.getId())).isPresent();
        // Stale admin rows replaced!
        assertThat(entryRepository.findById(monP1.getId())).isEmpty();
        assertThat(entryRepository.findById(monP2.getId())).isEmpty();

        // DS Lab mapped to 1BCSL306 (NOT 1BCS305), Git Lab to 1BCSL307A, OOPJ Lab to 1BCS302!
        var entries = entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId);
        assertThat(entries.stream().anyMatch(e -> e.getDayOfWeek() == DayOfWeek.TUESDAY && "1BCSL306".equals(e.getRawSubjectText()) && e.getSpanPeriods() == 3)).isTrue();
        assertThat(entries.stream().anyMatch(e -> e.getDayOfWeek() == DayOfWeek.WEDNESDAY && "1BCS302".equals(e.getRawSubjectText()) && e.getSpanPeriods() == 3)).isTrue();
        assertThat(entries.stream().anyMatch(e -> e.getDayOfWeek() == DayOfWeek.THURSDAY && "1BCSL307A".equals(e.getRawSubjectText()) && e.getSpanPeriods() == 2)).isTrue();
        assertThat(applied.path("remainingBlockers")).isEmpty();
        assertThat(applied.path("jobDetail").path("job").path("jobStatus").asText()).isEqualTo("READY_TO_PUBLISH");
        assertThat(entryRepository.findByImportJobIdOrderByRowIndexAsc(jobId).stream()
                .filter(e -> e.getDayOfWeek() == DayOfWeek.MONDAY && "P1".equals(e.getRawPeriodText())).count()).isEqualTo(1);
    }

    @Test
    @Order(3)
    void contextAwareFacultyBulkImportTemplateAndAutoAssignReuseExistingFaculty() throws Exception {
        Path sample = Path.of(System.getenv("TEMP"), "smartcampus-timetable-imports", "680de7ce-1bc4-40a3-8a69-522edc64cc4c.jpeg");
        if (!Files.exists(sample)) {
            sample = Path.of(System.getProperty("user.home"), "Downloads", "WhatsApp Image 2026-12-24 at 9.57.40 AM.jpeg");
        }
        assumeTrue(Files.exists(sample), "Real college timetable JPEG not present; skipping faculty context test");

        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");
        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"CSFC\",\"name\":\"Computer Science FacultyCtx\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"2029-30\",\"startDate\":\"2029-08-01\",\"endDate\":\"2030-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":3,\"startDate\":\"2029-08-01\",\"endDate\":\"2029-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();
        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"B\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        byte[] bytes = Files.readAllBytes(sample);
        var stored = fileService.validateAndStore(new MockMultipartFile("file", "ctx.jpeg", "image/jpeg", bytes));
        Instant now = Instant.now();
        UUID jobId = UUID.randomUUID();
        TimetableImportJobEntity job = new TimetableImportJobEntity(
                jobId, "ctx.jpeg", "image/jpeg", ImportSourceFormat.JPEG, stored.sizeBytes(), stored.sha256Hex(),
                stored.tempStorageKey(), 1, null, UUID.fromString(yearId), UUID.fromString(deptId),
                UUID.fromString(semId), UUID.fromString(secId), LocalDate.of(2029, 8, 1), LocalDate.of(2030, 5, 31),
                ImportJobStatus.REVIEW_REQUIRED, adminId, now, now.plusSeconds(3600)
        );
        job.setExtractionMethod("IMAGE_OCR");
        jobRepository.save(job);

        // Include one grid alias token (MSC) and one genuinely unregistered name to test blank template fields
        TimetableImportEntryEntity e1 = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 0, 1, ImportMatchStatus.UNRECOGNIZED, now);
        e1.setDayOfWeek(DayOfWeek.WEDNESDAY); e1.setRawPeriodText("P5"); e1.setRawTimeText("14:00-16:45");
        e1.setStartTime(LocalTime.of(14, 0)); e1.setEndTime(LocalTime.of(16, 45)); e1.setSpanPeriods(3);
        e1.setRawSubjectText("1BCS302"); e1.setRawFacultyText("MSC + PTS"); e1.setClassType(ClassType.LAB);
        entryRepository.save(e1);

        TimetableImportEntryEntity e2 = new TimetableImportEntryEntity(UUID.randomUUID(), jobId, 1, 1, ImportMatchStatus.UNRECOGNIZED, now);
        e2.setDayOfWeek(DayOfWeek.FRIDAY); e2.setRawPeriodText("P7"); e2.setRawTimeText("15:50-16:45");
        e2.setStartTime(LocalTime.of(15, 50)); e2.setEndTime(LocalTime.of(16, 45));
        e2.setRawSubjectText("1BCS399"); e2.setRawFacultyText("Dr. Unregistered Person"); e2.setClassType(ClassType.LECTURE);
        entryRepository.save(e2);

        // 1. Faculty context endpoint extracts & deduplicates registered + missing faculty
        JsonNode ctx = objectMapper.readTree(mockMvc.perform(
                        get("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/faculty-context")
                                .session(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(ctx.path("departmentCode").asText()).isEqualTo("CSFC");
        assertThat(ctx.path("semesterNumber").asInt()).isEqualTo(3);
        assertThat(ctx.path("sectionName").asText()).isEqualTo("B");
        assertThat(ctx.path("registeredCount").asInt()).isGreaterThanOrEqualTo(10);
        assertThat(ctx.path("missingCount").asInt()).isEqualTo(1);
        assertThat(ctx.path("faculty").toString()).contains("FAC902").contains("Unregistered Person");

        // 2. Missing faculty Excel template includes ONLY the missing faculty & leaves ID/email/mobile blank
        byte[] xlsxBytes = mockMvc.perform(
                        get("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/missing-faculty-template?format=xlsx")
                                .session(admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (org.apache.poi.ss.usermodel.Workbook wb = org.apache.poi.ss.usermodel.WorkbookFactory.create(new java.io.ByteArrayInputStream(xlsxBytes))) {
            assertThat(wb.getSheet("Instructions")).isNotNull();
            var sheet = wb.getSheet("MissingFaculty");
            assertThat(sheet.getLastRowNum()).isEqualTo(1);
            var row = sheet.getRow(1);
            assertThat(row.getCell(0).getStringCellValue()).isBlank(); // faculty_id NOT fabricated
            assertThat(row.getCell(1).getStringCellValue()).isEqualTo("Unregistered");
            assertThat(row.getCell(2).getStringCellValue()).isEqualTo("Person");
            assertThat(row.getCell(3).getStringCellValue()).isBlank(); // email NOT fabricated
            assertThat(row.getCell(4).getStringCellValue()).isBlank(); // mobile NOT fabricated
            assertThat(row.getCell(5).getStringCellValue()).isEqualTo("CSFC");
        }

        // 3. Auto-assign faculty creates missing unambiguous assignments in CSFC Sec B and is idempotent
        JsonNode firstAssign = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/auto-assign-faculty")
                                .session(admin).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(firstAssign.path("assignmentsCreated").asInt()).isGreaterThanOrEqualTo(10);
        assertThat(firstAssign.path("missingFaculty")).hasSize(1);

        JsonNode secondAssign = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/admin/timetables/intelligent-import/jobs/" + jobId + "/auto-assign-faculty")
                                .session(admin).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(secondAssign.path("assignmentsCreated").asInt()).isZero();
    }
}
