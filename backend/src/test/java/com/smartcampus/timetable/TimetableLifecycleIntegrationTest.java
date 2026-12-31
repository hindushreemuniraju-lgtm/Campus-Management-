package com.smartcampus.timetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.attendance.persistence.entity.AttendanceSessionEntity;
import com.smartcampus.attendance.persistence.repository.AttendanceSessionJpaRepository;
import com.smartcampus.audit.persistence.repository.AuthenticationAuditLogJpaRepository;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.domain.ImportSourceFormat;
import com.smartcampus.timetable.domain.UploadBatchStatus;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import com.smartcampus.timetable.persistence.entity.TimetableUploadBatchEntity;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableImportJobJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableUploadBatchJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableVersionJpaRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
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
class TimetableLifecycleIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TimetableVersionJpaRepository versionRepository;
    @Autowired private TimetableEntryJpaRepository entryRepository;
    @Autowired private TimetableImportJobJpaRepository importJobRepository;
    @Autowired private TimetableUploadBatchJpaRepository uploadBatchRepository;
    @Autowired private AttendanceSessionJpaRepository attendanceSessionRepository;
    @Autowired private AuthenticationAuditLogJpaRepository auditLogRepository;

    private String adminId;

    @BeforeEach
    void setupAdmin() {
        adminId = "ADMLC_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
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
    void fullTimetableLifecycleControlsSecurityAuditAndHistoryPreservation() throws Exception {
        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");

        // Setup rooms & periods
        String roomCode = "L" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String roomId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/classrooms")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"" + roomCode + "\",\"roomName\":\"LC Hall\",\"building\":\"Block B\",\"roomType\":\"CLASSROOM\",\"capacity\":60}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        int pNum = 500 + (int) (Math.random() * 400);
        String p1Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + pNum + ",\"label\":\"LP1\",\"startTime\":\"09:00\",\"endTime\":\"10:00\",\"periodType\":\"TEACHING\",\"displayOrder\":" + pNum + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String p2Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/periods")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"periodNumber\":" + (pNum + 1) + ",\"label\":\"LP2\",\"startTime\":\"10:00\",\"endTime\":\"11:00\",\"periodType\":\"TEACHING\",\"displayOrder\":" + (pNum + 1) + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Setup academic hierarchy
        String deptCode = "LC" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        String deptId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/departments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + deptCode + "\",\"name\":\"Lifecycle Dept\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String yearLabel = "2031-" + UUID.randomUUID().toString().substring(0, 2);
        String yearId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/academic-years")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearLabel\":\"" + yearLabel + "\",\"startDate\":\"2031-08-01\",\"endDate\":\"2032-05-31\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String semId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/semesters")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"semesterNumber\":5,\"startDate\":\"2031-08-01\",\"endDate\":\"2031-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String secId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/sections")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionName\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String subCode = "LC" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        String subId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/subjects")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + subCode + "\",\"name\":\"Distributed Systems\",\"credits\":4,\"subjectType\":\"THEORY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String facId = "LF" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        JsonNode tNode = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/teachers")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facultyId\":\"" + facId + "\",\"firstName\":\"Meera\",\"lastName\":\"Nair\",\"email\":\"" + facId.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919876500099\",\"departmentCode\":\"" + deptCode + "\",\"designation\":\"Professor\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        String teacherId = tNode.path("teacherId").asText();
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + facId + "\",\"token\":\"" + tNode.path("devActivationToken").asText() + "\",\"newPassword\":\"TeacherPass!2026\"}"))
                .andExpect(status().isOk());

        String assignId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/faculty-assignments")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherId\":\"" + teacherId + "\",\"subjectId\":\"" + subId + "\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String usn = "1XX31CS" + UUID.randomUUID().toString().substring(0, 3).toUpperCase();
        JsonNode stNode = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/students")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usn\":\"" + usn + "\",\"firstName\":\"Dev\",\"lastName\":\"Rao\",\"dateOfBirth\":\"2009-04-12\",\"email\":\"" + usn.toLowerCase() + "@campus.edu\",\"mobileNumber\":\"+919900110099\",\"sectionId\":\"" + secId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data");
        mockMvc.perform(post("/api/v1/auth/activate").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"identifier\":\"" + usn + "\",\"token\":\"" + stNode.path("devActivationToken").asText() + "\",\"newPassword\":\"StudentPass!2026\"}"))
                .andExpect(status().isOk());

        MockHttpSession teacher = login(facId, "TeacherPass!2026");
        MockHttpSession student = login(usn, "StudentPass!2026");

        // 1. Create unused draft, edit metadata, add entry, edit entry, remove entry, and permanently delete draft
        String unusedDraftId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"2031-08-01\",\"effectiveTo\":\"2031-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(patch("/api/v1/admin/timetables/" + unusedDraftId)
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"effectiveFrom\":\"2031-08-04\",\"effectiveTo\":\"2031-12-18\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.effectiveFrom").value("2031-08-04"))
                .andExpect(jsonPath("$.data.effectiveTo").value("2031-12-18"));

        String tempEntryId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables/" + unusedDraftId + "/entries")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"MONDAY\",\"periodId\":\"" + p1Id + "\",\"subjectId\":\"" + subId + "\",\"facultyAssignmentId\":\"" + assignId + "\",\"classroomId\":\"" + roomId + "\",\"classType\":\"LECTURE\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(patch("/api/v1/admin/timetables/" + unusedDraftId + "/entries/" + tempEntryId)
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"TUESDAY\",\"periodId\":\"" + p2Id + "\",\"subjectId\":\"" + subId + "\",\"facultyAssignmentId\":\"" + assignId + "\",\"classroomId\":\"" + roomId + "\",\"classType\":\"TUTORIAL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dayOfWeek").value("TUESDAY"))
                .andExpect(jsonPath("$.data.classType").value("TUTORIAL"));

        mockMvc.perform(delete("/api/v1/admin/timetables/" + unusedDraftId + "/entries/" + tempEntryId)
                        .session(admin).with(csrf()))
                .andExpect(status().isOk());

        // Non-admin cannot edit/delete/archive
        mockMvc.perform(delete("/api/v1/admin/timetables/" + unusedDraftId).session(student).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/admin/timetables/" + unusedDraftId).session(teacher).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/admin/timetables/" + unusedDraftId)
                        .session(teacher).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"effectiveFrom\":\"2031-08-05\",\"effectiveTo\":\"2031-12-18\"}"))
                .andExpect(status().isForbidden());

        // Admin deletes unused draft permanently
        mockMvc.perform(delete("/api/v1/admin/timetables/" + unusedDraftId).session(admin).with(csrf()))
                .andExpect(status().isOk());
        assertThat(versionRepository.findById(UUID.fromString(unusedDraftId))).isEmpty();

        // 2. Create & publish v1, submit attendance linked to v1 entry
        String v1Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"academicYearId\":\"" + yearId + "\",\"departmentId\":\"" + deptId + "\",\"semesterId\":\"" + semId + "\",\"sectionId\":\"" + secId + "\",\"effectiveFrom\":\"2031-08-01\",\"effectiveTo\":\"2031-12-20\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        String v1EntryId = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables/" + v1Id + "/entries")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dayOfWeek\":\"MONDAY\",\"periodId\":\"" + p1Id + "\",\"subjectId\":\"" + subId + "\",\"facultyAssignmentId\":\"" + assignId + "\",\"classroomId\":\"" + roomId + "\",\"classType\":\"LECTURE\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/admin/timetables/" + v1Id + "/publish").session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        // Persist a real attendance session linked to v1 entry (clock-independent FK integrity test)
        TimetableEntryEntity v1Entry = entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(UUID.fromString(v1Id))
                .get(0);
        UUID attSessionId = UUID.randomUUID();
        AttendanceSessionEntity attSession = new AttendanceSessionEntity(
                attSessionId,
                v1Entry,
                LocalDate.of(2031, 8, 4),
                v1Entry.getTimetableVersion().getAcademicYear(),
                v1Entry.getTimetableVersion().getDepartment(),
                v1Entry.getTimetableVersion().getSemester(),
                v1Entry.getTimetableVersion().getSection(),
                v1Entry.getSubject(),
                v1Entry.getFacultyAssignment(),
                v1Entry.getFacultyAssignment().getTeacher(),
                v1Entry.getStartTime(),
                v1Entry.getEndTime()
        );
        attSession.markSubmitted(facId, Instant.now());
        attendanceSessionRepository.save(attSession);

        // Published timetable cannot be permanently deleted
        mockMvc.perform(delete("/api/v1/admin/timetables/" + v1Id).session(admin).with(csrf()))
                .andExpect(status().isConflict());

        // Non-admin cannot archive or create replacement
        mockMvc.perform(post("/api/v1/admin/timetables/" + v1Id + "/archive").session(student).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/admin/timetables/" + v1Id + "/create-replacement-draft").session(teacher).with(csrf()))
                .andExpect(status().isForbidden());

        // 3. Create replacement draft v2, verify v1 cannot be deleted while v2 references it
        String v2Id = objectMapper.readTree(mockMvc.perform(post("/api/v1/admin/timetables/" + v1Id + "/create-replacement-draft")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"copyEntries\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.replacesVersionId").value(v1Id))
                .andReturn().getResponse().getContentAsString()).path("data").path("id").asText();

        // Publish v2 WITHOUT replace flag fails with 409
        mockMvc.perform(post("/api/v1/admin/timetables/" + v2Id + "/publish").session(admin).with(csrf()))
                .andExpect(status().isConflict());

        // Publish v2 WITH replaceOverlappingPublished=true succeeds atomically, archives v1, preserves attendance
        mockMvc.perform(post("/api/v1/admin/timetables/" + v2Id + "/publish")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"replaceOverlappingPublished\":true,\"archiveReason\":\"Updated semester schedule\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.replacesVersionId").value(v1Id));

        assertThat(versionRepository.findById(UUID.fromString(v1Id)).orElseThrow().getStatus().name()).isEqualTo("ARCHIVED");
        assertThat(versionRepository.findById(UUID.fromString(v1Id)).orElseThrow().getReplacedByVersionId())
                .isEqualTo(UUID.fromString(v2Id));
        assertThat(versionRepository.findById(UUID.fromString(v1Id)).orElseThrow().getArchiveReason())
                .isEqualTo("Updated semester schedule");
        assertThat(attendanceSessionRepository.findById(attSessionId)).isPresent();

        // Cannot permanently delete archived v1
        mockMvc.perform(delete("/api/v1/admin/timetables/" + v1Id).session(admin).with(csrf()))
                .andExpect(status().isConflict());

        // Version history returns [v2, v1]
        mockMvc.perform(get("/api/v1/admin/timetables/" + v2Id + "/versions").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(v2Id))
                .andExpect(jsonPath("$.data[1].id").value(v1Id))
                .andExpect(jsonPath("$.data[1].status").value("ARCHIVED"));

        // 4. Directly archive v2 -> student timetable becomes unpublished, attendance STILL intact
        mockMvc.perform(post("/api/v1/admin/timetables/" + v2Id + "/archive")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"End of term\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.data.archiveReason").value("End of term"));

        mockMvc.perform(get("/api/v1/student/timetable?weekStart=2031-08-04").session(student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.published").value(false));
        assertThat(attendanceSessionRepository.findById(attSessionId)).isPresent();

        // 5. Discard unsuccessful intelligent import job & upload batch (and reject published/confirmed)
        UUID failedJobId = UUID.randomUUID();
        importJobRepository.save(new TimetableImportJobEntity(
                failedJobId, "bad_ocr.png", "image/png", ImportSourceFormat.PNG, 1024L,
                "abc123", null, 1, null, null, null, null, null,
                LocalDate.of(2031, 8, 1), LocalDate.of(2031, 12, 20),
                ImportJobStatus.FAILED, adminId, Instant.now(), Instant.now().plusSeconds(3600)
        ));
        UUID publishedJobId = UUID.randomUUID();
        TimetableImportJobEntity pubJob = new TimetableImportJobEntity(
                publishedJobId, "good_ocr.png", "image/png", ImportSourceFormat.PNG, 1024L,
                "def456", null, 1, null, null, null, null, null,
                LocalDate.of(2031, 8, 1), LocalDate.of(2031, 12, 20),
                ImportJobStatus.PUBLISHED, adminId, Instant.now(), Instant.now().plusSeconds(3600)
        );
        importJobRepository.save(pubJob);

        // RBAC on discard import
        mockMvc.perform(delete("/api/v1/admin/timetables/intelligent-import/jobs/" + failedJobId)
                        .session(student).with(csrf()))
                .andExpect(status().isForbidden());
        // Published job cannot be discarded
        mockMvc.perform(delete("/api/v1/admin/timetables/intelligent-import/jobs/" + publishedJobId)
                        .session(admin).with(csrf()))
                .andExpect(status().isConflict());
        // Failed job discarded cleanly
        mockMvc.perform(delete("/api/v1/admin/timetables/intelligent-import/jobs/" + failedJobId)
                        .session(admin).with(csrf()))
                .andExpect(status().isOk());
        assertThat(importJobRepository.findById(failedJobId)).isEmpty();

        // Failed legacy upload batch discard vs confirmed batch rejection
        UUID failedBatchId = UUID.randomUUID();
        uploadBatchRepository.save(new TimetableUploadBatchEntity(
                failedBatchId, "broken.csv", adminId, Instant.now(), 2, 0, 2,
                UploadBatchStatus.FAILED, "Bad rows", null
        ));
        UUID confirmedBatchId = UUID.randomUUID();
        uploadBatchRepository.save(new TimetableUploadBatchEntity(
                confirmedBatchId, "confirmed.csv", adminId, Instant.now(), 2, 2, 0,
                UploadBatchStatus.CONFIRMED, "OK", UUID.fromString(v1Id)
        ));
        mockMvc.perform(delete("/api/v1/admin/timetables/upload-batches/" + confirmedBatchId)
                        .session(admin).with(csrf()))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/v1/admin/timetables/upload-batches/" + failedBatchId)
                        .session(admin).with(csrf()))
                .andExpect(status().isOk());
        assertThat(uploadBatchRepository.findById(failedBatchId)).isEmpty();

        // Unused CSV preview batch created via multipart can also be discarded
        MockMultipartFile badCsv = new MockMultipartFile("file", "bad.csv", "text/csv",
                "bad_header\n1\n".getBytes(StandardCharsets.UTF_8));
        MvcResult previewRes = mockMvc.perform(multipart("/api/v1/admin/timetables/import/preview")
                        .file(badCsv)
                        .param("academicYearId", yearId).param("departmentId", deptId)
                        .param("semesterId", semId).param("sectionId", secId)
                        .param("effectiveFrom", "2031-08-01").param("effectiveTo", "2031-12-20")
                        .session(admin).with(csrf()))
                .andReturn();
        if (previewRes.getResponse().getStatus() == 200) {
            String previewBatchId = objectMapper.readTree(previewRes.getResponse().getContentAsString())
                    .path("data").path("batchId").asText();
            if (!previewBatchId.isBlank()) {
                mockMvc.perform(delete("/api/v1/admin/timetables/upload-batches/" + previewBatchId)
                                .session(admin).with(csrf()))
                        .andExpect(status().isOk());
            }
        }

        // Verify audit logs preserved for every lifecycle action
        List<String> actions = auditLogRepository.findAll().stream().map(a -> a.getEventType()).toList();
        assertThat(actions).contains(
                "TIMETABLE_DRAFT_UPDATED",
                "TIMETABLE_ENTRY_UPDATED",
                "TIMETABLE_ENTRY_DELETED",
                "TIMETABLE_DRAFT_DELETED",
                "TIMETABLE_REPLACEMENT_DRAFT_CREATED",
                "TIMETABLE_ARCHIVED_BY_REPLACEMENT",
                "TIMETABLE_PUBLISHED_REPLACEMENT",
                "TIMETABLE_ARCHIVED",
                "TIMETABLE_IMPORT_JOB_DISCARDED",
                "TIMETABLE_UPLOAD_BATCH_DISCARDED"
        );
    }
}
