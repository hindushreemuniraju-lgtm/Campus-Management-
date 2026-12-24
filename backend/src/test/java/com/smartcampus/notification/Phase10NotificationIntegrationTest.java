package com.smartcampus.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.domain.NotificationPriority;
import com.smartcampus.notification.domain.RecipientType;
import com.smartcampus.notification.persistence.repository.NotificationOutboxJpaRepository;
import com.smartcampus.notification.service.NotificationOutboxService;
import com.smartcampus.notification.service.NotificationOutboxWorker;
import java.time.Instant;
import java.util.Map;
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
class Phase10NotificationIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private NotificationOutboxService outboxService;
    @Autowired private NotificationOutboxWorker outboxWorker;
    @Autowired private NotificationOutboxJpaRepository outboxRepository;

    private String adminId;
    private UUID user1Id;
    private String user1Login;
    private UUID user2Id;
    private String user2Login;

    @BeforeEach
    void setupUsers() {
        adminId = "ADM10_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN)
                .orElseGet(() -> roleRepository.save(new RoleEntity(UUID.randomUUID(), UserRole.ADMIN)));
        RoleEntity studentRole = roleRepository.findByName(UserRole.STUDENT)
                .orElseGet(() -> roleRepository.save(new RoleEntity(UUID.randomUUID(), UserRole.STUDENT)));

        userRepository.save(new UserEntity(
                UUID.randomUUID(), adminId, passwordEncoder.encode("StrongAdminPass!2026"),
                AccountStatus.ACTIVE, false, null, null, Set.of(adminRole)));

        user1Id = UUID.randomUUID();
        user1Login = "1N10CS" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        userRepository.save(new UserEntity(
                user1Id, user1Login, passwordEncoder.encode("StrongStudent!2026"),
                AccountStatus.ACTIVE, false, null, null, Set.of(studentRole)));

        user2Id = UUID.randomUUID();
        user2Login = "1N10CS" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        userRepository.save(new UserEntity(
                user2Id, user2Login, passwordEncoder.encode("StrongStudent!2026"),
                AccountStatus.ACTIVE, false, null, null, Set.of(studentRole)));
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
    void outboxDeduplicationWorkerDeliveryInboxSecurityAnnouncementsAndPreferences() throws Exception {
        MockHttpSession admin = login(adminId, "StrongAdminPass!2026");
        MockHttpSession student1 = login(user1Login, "StrongStudent!2026");
        MockHttpSession student2 = login(user2Login, "StrongStudent!2026");

        // 1. Admin creates and publishes announcement targeting ALL_USERS
        String annRes = mockMvc.perform(post("/api/v1/admin/announcements")
                        .session(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Exam Schedule\",\"message\":\"Check timetable\",\"priority\":\"HIGH\",\"targetScope\":\"ALL_USERS\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String annId = objectMapper.readTree(annRes).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/admin/announcements/" + annId + "/publish").session(admin).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.announcementStatus").value("PUBLISHED"));

        // 2. Worker processes outbox batch -> IN_APP notifications delivered
        int processed = outboxWorker.processBatch();
        assertThat(processed).isGreaterThanOrEqualTo(2);

        // 3. Student1 sees unread notification and marks it read; Student2 cannot mark Student1's notification
        mockMvc.perform(get("/api/v1/notifications/unread-count").session(student1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(1));

        String inboxJson = mockMvc.perform(get("/api/v1/notifications").session(student1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("Exam Schedule"))
                .andReturn().getResponse().getContentAsString();
        String recip1Id = objectMapper.readTree(inboxJson).path("data").path("content").get(0).path("recipientId").asText();

        mockMvc.perform(patch("/api/v1/notifications/" + recip1Id + "/read").session(student2).with(csrf()))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/notifications/" + recip1Id + "/read").session(student1).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));

        // 4. Preferences: disable IN_APP for ATTENDANCE, mandatory SECURITY remains enabled
        mockMvc.perform(patch("/api/v1/notifications/preferences")
                        .session(student1).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"preferences\":[{\"channel\":\"IN_APP\",\"category\":\"ATTENDANCE\",\"enabled\":false},{\"channel\":\"EMAIL\",\"category\":\"SECURITY\",\"enabled\":false}]}"))
                .andExpect(status().isOk());

        String dedupAtt = "TEST_PREF_SKIP:" + UUID.randomUUID();
        outboxService.enqueueInApp(
                NotificationEventType.ATTENDANCE_ABSENT, dedupAtt, user1Id,
                "Absence", "Test", NotificationPriority.NORMAL, "/student/attendance",
                "ATTENDANCE_RECORD", UUID.randomUUID(), null);
        // Duplicate key ignored idempotently
        outboxService.enqueueInApp(
                NotificationEventType.ATTENDANCE_ABSENT, dedupAtt, user1Id,
                "Absence", "Test", NotificationPriority.NORMAL, "/student/attendance",
                "ATTENDANCE_RECORD", UUID.randomUUID(), null);
        outboxWorker.processBatch();

        assertThat(outboxRepository.findAll().stream()
                .filter(o -> o.getDeduplicationKey().equals(dedupAtt))
                .toList())
                .hasSize(1)
                .first()
                .satisfies(o -> assertThat(o.getDeliveryStatus()).isEqualTo(DeliveryStatus.SKIPPED));

        // 5. Mock email delivery + Admin monitoring overview & RBAC
        String dedupEmail = "TEST_MOCK_EMAIL:" + UUID.randomUUID();
        outboxService.enqueue(
                NotificationEventType.TIMETABLE_PUBLISHED, NotificationChannel.EMAIL, dedupEmail,
                user1Id, "student1@smartcampus.edu", RecipientType.USER,
                "Timetable Published", Map.of("title", "TT"), "TIMETABLE_VERSION", UUID.randomUUID(), Instant.now().plusSeconds(3600));
        outboxWorker.processBatch();

        assertThat(outboxRepository.findAll().stream()
                .filter(o -> o.getDeduplicationKey().equals(dedupEmail))
                .findFirst().orElseThrow().getDeliveryStatus()).isEqualTo(DeliveryStatus.ACCEPTED);

        mockMvc.perform(get("/api/v1/admin/notifications/overview").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deliveredOrAcceptedCount").isNumber());

        mockMvc.perform(get("/api/v1/admin/notifications/overview").session(student1))
                .andExpect(status().isForbidden());
    }
}
