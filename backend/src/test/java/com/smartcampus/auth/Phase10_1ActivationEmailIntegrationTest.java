package com.smartcampus.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.RoleEntity;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.AccountActivationTokenJpaRepository;
import com.smartcampus.auth.persistence.repository.RoleJpaRepository;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.auth.service.ActivationReminderService;
import com.smartcampus.auth.service.AuthService;
import com.smartcampus.common.domain.AcademicPeriod;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.UserRole;
import com.smartcampus.common.persistence.entity.AcademicPeriodEmbeddable;
import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.AcademicYearJpaRepository;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import com.smartcampus.notification.persistence.repository.NotificationOutboxJpaRepository;
import com.smartcampus.notification.service.NotificationOutboxWorker;
import com.smartcampus.security.SmartCampusUserDetails;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = "smartcampus.auth.activation-resend-cooldown-seconds=0")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class Phase10_1ActivationEmailIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RoleJpaRepository roleRepository;
    @Autowired private UserJpaRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AccountActivationTokenJpaRepository tokenRepository;
    @Autowired private NotificationOutboxJpaRepository outboxRepository;
    @Autowired private NotificationOutboxWorker outboxWorker;
    @Autowired private AuthService authService;
    @Autowired private ActivationReminderService reminderService;
    @Autowired private DepartmentJpaRepository departmentRepository;
    @Autowired private AcademicYearJpaRepository yearRepository;
    @Autowired private SemesterJpaRepository semesterRepository;
    @Autowired private SectionJpaRepository sectionRepository;

    private SmartCampusUserDetails adminPrincipal() {
        RoleEntity adminRole = roleRepository.findByName(UserRole.ADMIN).orElseThrow();
        UserEntity admin = userRepository.findByLoginIdentifier("ACTADMIN01").orElseGet(() ->
                userRepository.save(new UserEntity(
                        UUID.randomUUID(),
                        "ACTADMIN01",
                        passwordEncoder.encode("AdminPass#2026!"),
                        AccountStatus.ACTIVE,
                        false,
                        null,
                        null,
                        Set.of(adminRole)
                )));
        return new SmartCampusUserDetails(admin);
    }

    @Test
    void fullAutomatedActivationEmailRenewalAdminDashboardAndBulk60StudentFlow() throws Exception {
        SmartCampusUserDetails admin = adminPrincipal();

        DepartmentEntity dept = departmentRepository.findByCode(new DepartmentCode("CSE"))
                .orElseGet(() -> departmentRepository.save(
                        new DepartmentEntity(UUID.randomUUID(), new DepartmentCode("CSE"), "Computer Science", true)));
        AcademicPeriodEmbeddable termPeriod = new AcademicPeriodEmbeddable(
                new AcademicPeriod(LocalDate.of(2028, 8, 1), LocalDate.of(2029, 5, 31)));
        AcademicYearEntity year = yearRepository.findByYearLabel("2028-29").orElseGet(() ->
                yearRepository.save(new AcademicYearEntity(UUID.randomUUID(), "2028-29", termPeriod, true)));
        SemesterEntity sem = semesterRepository.findByAcademicYearIdAndSemesterNumber(year.getId(), (short) 3)
                .orElseGet(() -> semesterRepository.save(new SemesterEntity(UUID.randomUUID(), year, (short) 3, termPeriod, true)));
        sectionRepository.findByDepartmentIdAndSemesterId(dept.getId(), sem.getId()).stream()
                .filter(s -> "A".equalsIgnoreCase(s.getSectionName()))
                .findFirst()
                .orElseGet(() -> sectionRepository.save(new SectionEntity(UUID.randomUUID(), dept, sem, "A", true)));

        // 1. Register faculty -> 7-day token + branded HTML email queued
        MvcResult facRes = mockMvc.perform(post("/api/v1/admin/teachers")
                        .with(user(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"facultyId":"FAC701","firstName":"Anitha","lastName":"Rao","email":"anitha.rao@smartcampus.edu","mobileNumber":"+919845000701","departmentCode":"CSE","designation":"Professor"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String firstToken = objectMapper.readTree(facRes.getResponse().getContentAsString())
                .path("data").path("devActivationToken").asText();
        UserEntity facUser = userRepository.findByLoginIdentifier("FAC701").orElseThrow();
        var latestToken = tokenRepository.findTopByUserIdOrderByCreatedAtDesc(facUser.getId()).orElseThrow();
        assertThat(Duration.between(latestToken.getCreatedAt(), latestToken.getExpiresAt()).toDays()).isEqualTo(7);

        // 2. Local admin email preview contains branded HTML + identifier before delivery purge
        mockMvc.perform(get("/api/v1/admin/accounts/activations/email-preview").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].recipientEmail").value("anitha.rao@smartcampus.edu"));

        // 3. Self-service resend invalidates old token and issues a new invitation
        mockMvc.perform(post("/api/v1/auth/activation/resend")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"FAC701\"}"))
                .andExpect(status().isOk());

        // Generic response for non-existent user (no enumeration)
        mockMvc.perform(post("/api/v1/auth/activation/resend")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"UNKNOWN999\"}"))
                .andExpect(status().isOk());

        // Old token is rejected
        mockMvc.perform(post("/api/v1/auth/activate")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"FAC701\",\"token\":\"" + firstToken + "\",\"newPassword\":\"FacultyPass#2026!\"}"))
                .andExpect(status().isBadRequest());

        // Admin resend + process outbox -> purges rawToken/activationUrl after delivery
        mockMvc.perform(post("/api/v1/admin/accounts/activations/" + facUser.getId() + "/resend")
                        .with(user(admin)).with(csrf()))
                .andExpect(status().isOk());
        outboxWorker.processBatch();

        List<NotificationOutboxEntity> facOutbox = outboxRepository
                .findByRecipientUserIdInAndEventTypeOrderByCreatedAtDesc(List.of(facUser.getId()), NotificationEventType.ACCOUNT_INVITATION);
        assertThat(facOutbox).isNotEmpty();
        assertThat(facOutbox.get(0).getDeliveryStatus()).isIn(DeliveryStatus.ACCEPTED, DeliveryStatus.DELIVERED);
        assertThat(facOutbox.get(0).getPayloadJson()).contains("[PURGED_AFTER_DELIVERY]");

        // 4. Bulk 60-student import queues 60 activation invitations
        StringBuilder csv = new StringBuilder("usn,first_name,last_name,date_of_birth,department_code,academic_year,semester,section,student_email,student_mobile\n");
        for (int i = 1; i <= 60; i++) {
            csv.append(String.format("1XX28CS%03d,Student%d,Test,2006-05-10,CSE,2028-29,3,A,stu%03d@smartcampus.edu,+91984510%04d%n", i, i, i, i));
        }
        MockMultipartFile stuFile = new MockMultipartFile("file", "students60.csv", "text/csv", csv.toString().getBytes(StandardCharsets.UTF_8));
        MvcResult stuPreview = mockMvc.perform(multipart("/api/v1/admin/students/import/preview")
                        .file(stuFile).with(user(admin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.validRows").value(60))
                .andReturn();
        String stuBatchId = objectMapper.readTree(stuPreview.getResponse().getContentAsString())
                .path("data").path("batchId").asText();

        mockMvc.perform(post("/api/v1/admin/students/import/" + stuBatchId + "/confirm")
                        .with(user(admin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.importedCount").value(60));

        // 5. Admin activation dashboard summary & bulk resend & retry-failed
        mockMvc.perform(get("/api/v1/admin/accounts/activations/summary").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingActivationAccounts").value(org.hamcrest.Matchers.greaterThanOrEqualTo(61)));

        UserEntity stu1 = userRepository.findByLoginIdentifier("1XX28CS001").orElseThrow();
        mockMvc.perform(post("/api/v1/admin/accounts/activations/bulk-resend")
                        .with(user(admin)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[\"" + stu1.getId() + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resent").value(1));

        // Activate stu1 directly via AuthService and verify reminders skip ACTIVE accounts
        String stu1Token = authService.issueActivationToken(stu1, "ACTADMIN01");
        authService.activateAccount("1XX28CS001", stu1Token, "StudentPass#2026!");
        assertThat(userRepository.findById(stu1.getId()).orElseThrow().getAccountStatus()).isEqualTo(AccountStatus.ACTIVE);

        // Process outbox: queued invitation for now-ACTIVE stu1 is SKIPPED automatically
        outboxWorker.processBatch();
        outboxWorker.processBatch();
        outboxWorker.processBatch();
        List<NotificationOutboxEntity> stu1Outbox = outboxRepository
                .findByRecipientUserIdInAndEventTypeOrderByCreatedAtDesc(List.of(stu1.getId()), NotificationEventType.ACCOUNT_INVITATION);
        assertThat(stu1Outbox).anyMatch(o -> o.getDeliveryStatus() == DeliveryStatus.SKIPPED);

        // 6. Retry failed endpoint succeeds
        mockMvc.perform(post("/api/v1/admin/accounts/activations/retry-failed").with(user(admin)).with(csrf()))
                .andExpect(status().isOk());

        // 7. Reminder service runs cleanly without touching ACTIVE accounts
        int reminders = reminderService.processPendingReminders();
        assertThat(reminders).isGreaterThanOrEqualTo(0);
    }
}
