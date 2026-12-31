package com.smartcampus.notification.service;

import com.smartcampus.attendance.persistence.entity.AttendanceCorrectionRequestEntity;
import com.smartcampus.attendance.persistence.entity.AttendanceRecordEntity;
import com.smartcampus.attendance.persistence.entity.AttendanceSessionEntity;
import com.smartcampus.attendance.persistence.repository.AttendanceRecordJpaRepository;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.domain.AttendanceStatus;
import com.smartcampus.common.util.AttendanceCalculator;
import com.smartcampus.common.util.AttendanceDeadlinePreview;
import com.smartcampus.examination.persistence.entity.AssessmentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentMarkEntity;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.domain.NotificationPriority;
import com.smartcampus.notification.domain.RecipientType;
import com.smartcampus.student.persistence.entity.ParentEntity;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.entity.StudentEntity;
import com.smartcampus.student.persistence.entity.StudentParentEntity;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentJpaRepository;
import com.smartcampus.student.persistence.repository.StudentParentJpaRepository;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import com.smartcampus.timetable.persistence.entity.ClassAdjustmentRequestEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Publishes domain-aligned notification events into the transactional outbox within
 * the active business transaction. Never exposes raw tokens or other students' records.
 */
@Service
public class AcademicNotificationEventPublisher {

    private static final DateTimeFormatter IST_FORMATTER =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a z").withZone(ZoneId.of("Asia/Kolkata"));

    private final NotificationOutboxService outboxService;
    private final UserJpaRepository userRepository;
    private final StudentJpaRepository studentRepository;
    private final TeacherJpaRepository teacherRepository;
    private final StudentParentJpaRepository studentParentRepository;
    private final StudentEnrollmentJpaRepository enrollmentRepository;
    private final AttendanceRecordJpaRepository attendanceRecordRepository;
    private final String institutionContact;
    private final String frontendBaseUrl;
    private final BigDecimal vtuMinPercentage;

    public AcademicNotificationEventPublisher(
            NotificationOutboxService outboxService,
            UserJpaRepository userRepository,
            StudentJpaRepository studentRepository,
            TeacherJpaRepository teacherRepository,
            StudentParentJpaRepository studentParentRepository,
            StudentEnrollmentJpaRepository enrollmentRepository,
            AttendanceRecordJpaRepository attendanceRecordRepository,
            @Value("${smartcampus.notifications.institution-contact:Academic Office}") String institutionContact,
            @Value("${smartcampus.notifications.frontend-base-url:http://localhost:5173}") String frontendBaseUrl,
            @Value("${smartcampus.attendance.minimum-percentage:85}") BigDecimal vtuMinPercentage
    ) {
        this.outboxService = outboxService;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.studentParentRepository = studentParentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.institutionContact = institutionContact;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/") ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1) : frontendBaseUrl;
        this.vtuMinPercentage = vtuMinPercentage;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishAccountInvitation(UserEntity user, Instant expiresAt) {
        publishAccountInvitation(user, expiresAt, null);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishAccountInvitation(UserEntity user, Instant expiresAt, String rawToken) {
        enqueueActivationEmail(
                user,
                expiresAt,
                rawToken,
                "INVITE:" + user.getId() + ":" + expiresAt.toEpochMilli() + ":" + UUID.randomUUID().toString().substring(0, 6),
                "Activate your SmartCampus account",
                "ACCOUNT_INVITATION_EMAIL"
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishAccountActivationReminder(UserEntity user, Instant expiresAt, String rawToken, int reminderDay) {
        enqueueActivationEmail(
                user,
                expiresAt,
                rawToken,
                "REMIND" + reminderDay + ":" + user.getId(),
                "Reminder: Activate your SmartCampus account",
                "ACCOUNT_ACTIVATION_REMINDER_" + reminderDay + "D"
        );
    }

    private void enqueueActivationEmail(
            UserEntity user,
            Instant expiresAt,
            String rawToken,
            String dedupKey,
            String subject,
            String templateKey
    ) {
        String email = resolveUserEmail(user);
        if (email == null || email.isBlank()) {
            return;
        }
        String recipientName = resolveUserDisplayName(user);
        String identifier = user.getLoginIdentifier();
        String expiresAtIst = IST_FORMATTER.format(expiresAt);
        String activationUrl = frontendBaseUrl + "/activate?identifier="
                + URLEncoder.encode(identifier, StandardCharsets.UTF_8)
                + (rawToken != null && !rawToken.isBlank()
                ? "&token=" + URLEncoder.encode(rawToken, StandardCharsets.UTF_8)
                : "");

        String htmlBody = buildBrandedActivationHtml(recipientName, identifier, activationUrl, expiresAtIst);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("recipientName", recipientName);
        payload.put("identifier", identifier);
        payload.put("expiresAtIst", expiresAtIst);
        payload.put("templateKey", templateKey);
        payload.put("activationUrl", activationUrl);
        payload.put("htmlBody", htmlBody);

        outboxService.enqueue(
                NotificationEventType.ACCOUNT_INVITATION,
                NotificationChannel.EMAIL,
                dedupKey,
                user.getId(),
                email,
                RecipientType.USER,
                subject,
                payload,
                "USER_ACCOUNT",
                user.getId(),
                expiresAt
        );
    }

    private String buildBrandedActivationHtml(
            String recipientName,
            String identifier,
            String activationUrl,
            String expiresAtIst
    ) {
        String safeName = escapeHtml(recipientName);
        String safeId = escapeHtml(identifier);
        String safeUrl = escapeHtml(activationUrl);
        String safeExpiry = escapeHtml(expiresAtIst);
        return "<div style=\"font-family:Inter,Segoe UI,Arial,sans-serif;max-width:600px;margin:0 auto;padding:24px;border:1px solid #e2e8f0;border-radius:12px;background:#ffffff;color:#0f172a\">"
                + "<div style=\"border-bottom:2px solid #0f766e;padding-bottom:12px;margin-bottom:20px\">"
                + "<h2 style=\"margin:0;color:#0f766e\">SmartCampus — Account Activation</h2>"
                + "<p style=\"margin:4px 0 0;font-size:13px;color:#475569\">Your Campus. Connected.</p>"
                + "</div>"
                + "<p>Hello <strong>" + safeName + "</strong>,</p>"
                + "<p>Your SmartCampus account has been created in <code>PENDING_ACTIVATION</code> status for identifier <strong>" + safeId + "</strong>.</p>"
                + "<p><a href=\"" + safeUrl + "\" style=\"display:inline-block;padding:10px 18px;background:#0f766e;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600\">Activate Your Account</a></p>"
                + "<p style=\"font-size:13px;color:#475569\"><strong>Instructions:</strong> Open the secure link above, confirm your USN / Faculty ID (<strong>" + safeId + "</strong>), and set your permanent password. This one-time link expires on <strong>" + safeExpiry + "</strong>.</p>"
                + "<p style=\"font-size:12px;color:#64748b\">Need help? Contact " + escapeHtml(institutionContact) + ".</p>"
                + "</div>";
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishPasswordReset(UserEntity user, Instant expiresAt) {
        publishPasswordReset(user, expiresAt, null);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishPasswordReset(UserEntity user, Instant expiresAt, String rawToken) {
        String email = resolveUserEmail(user);
        if (email == null || email.isBlank()) {
            return;
        }
        String recipientName = resolveUserDisplayName(user);
        String identifier = user.getLoginIdentifier();
        String expiresAtIst = IST_FORMATTER.format(expiresAt);
        String resetUrl = frontendBaseUrl + "/reset-password"
                + (rawToken != null && !rawToken.isBlank()
                ? "?token=" + URLEncoder.encode(rawToken, StandardCharsets.UTF_8)
                : "");

        String htmlBody = "<div style=\"font-family:Inter,Segoe UI,Arial,sans-serif;max-width:600px;margin:0 auto;padding:24px;border:1px solid #e2e8f0;border-radius:12px;background:#ffffff;color:#0f172a\">"
                + "<div style=\"border-bottom:2px solid #0f766e;padding-bottom:12px;margin-bottom:20px\">"
                + "<h2 style=\"margin:0;color:#0f766e\">SmartCampus — Password Recovery</h2>"
                + "<p style=\"margin:4px 0 0;font-size:13px;color:#475569\">Your Campus. Connected.</p>"
                + "</div>"
                + "<p>Hello <strong>" + escapeHtml(recipientName) + "</strong>,</p>"
                + "<p>A password reset was requested for account <strong>" + escapeHtml(identifier) + "</strong>.</p>"
                + (rawToken != null && !rawToken.isBlank()
                ? "<p><a href=\"" + escapeHtml(resetUrl) + "\" style=\"display:inline-block;padding:10px 18px;background:#0f766e;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600\">Reset Password</a></p>"
                : "")
                + "<p style=\"font-size:13px;color:#475569\">This one-time link expires on <strong>" + escapeHtml(expiresAtIst) + "</strong>. If you did not request this, you can safely ignore this email.</p>"
                + "<p style=\"font-size:12px;color:#64748b\">Need help? Contact " + escapeHtml(institutionContact) + ".</p>"
                + "</div>";

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("identifier", identifier);
        payload.put("expiresAtIst", expiresAtIst);
        payload.put("templateKey", "PASSWORD_RESET_EMAIL");
        if (rawToken != null && !rawToken.isBlank()) {
            payload.put("resetUrl", resetUrl);
            payload.put("htmlBody", htmlBody);
        }

        outboxService.enqueue(
                NotificationEventType.PASSWORD_RESET,
                NotificationChannel.EMAIL,
                "PWRESET:" + user.getId() + ":" + expiresAt.toEpochMilli(),
                user.getId(),
                email,
                RecipientType.USER,
                "SmartCampus Password Reset Request",
                payload,
                "USER_ACCOUNT",
                user.getId(),
                expiresAt
        );
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishAttendanceSubmittedEvents(AttendanceSessionEntity session, List<AttendanceRecordEntity> records) {
        Instant deadline = session.getOriginalSubmittedAt().plus(Duration.ofHours(24));
        String deadlineIst = IST_FORMATTER.format(deadline);
        String lecturerName = session.getTeacher().getFirstName() + " " + session.getTeacher().getLastName();
        String subjectLabel = session.getSubject().getCode().value() + " — " + session.getSubject().getName();
        String classTime = session.getScheduledStartTime().toString().substring(0, 5)
                + " - " + session.getScheduledEndTime().toString().substring(0, 5);

        List<UUID> studentIds = records.stream().map(r -> r.getStudent().getId()).toList();
        Map<UUID, UUID> studentUserMap = new HashMap<>();
        for (UserEntity u : userRepository.findByStudentIdIn(studentIds)) {
            studentUserMap.put(u.getStudentId(), u.getId());
        }

        for (AttendanceRecordEntity rec : records) {
            UUID studentId = rec.getStudent().getId();
            UUID userId = studentUserMap.get(studentId);
            if (rec.getCurrentStatus() == AttendanceStatus.ABSENT) {
                if (userId != null) {
                    outboxService.enqueueInApp(
                            NotificationEventType.ATTENDANCE_ABSENT,
                            "ATT_ABSENT_INAPP:" + rec.getId(),
                            userId,
                            "Absence Recorded: " + session.getSubject().getCode().value(),
                            "You were marked ABSENT for " + subjectLabel + " on " + session.getClassDate()
                                    + " (" + classTime + "). Correction deadline: " + deadlineIst + ".",
                            NotificationPriority.HIGH,
                            "/student/attendance/corrections",
                            "ATTENDANCE_RECORD",
                            rec.getId(),
                            null
                    );
                }
                List<StudentParentEntity> links = studentParentRepository.findByStudentId(studentId);
                for (StudentParentEntity link : links) {
                    ParentEntity parent = link.getParent();
                    if (parent.isWhatsappConsentGiven() && parent.getMobileNumber() != null && !parent.getMobileNumber().isBlank()) {
                        Map<String, Object> waPayload = new LinkedHashMap<>();
                        waPayload.put("studentName", rec.getStudent().getFirstName() + " " + rec.getStudent().getLastName());
                        waPayload.put("usn", rec.getStudent().getUsn().value());
                        waPayload.put("subjectName", subjectLabel);
                        waPayload.put("classTime", classTime);
                        waPayload.put("classDate", session.getClassDate().toString());
                        waPayload.put("lecturerName", lecturerName);
                        waPayload.put("approvedContact", institutionContact);
                        waPayload.put("deadlineIst", deadlineIst);
                        outboxService.enqueue(
                                NotificationEventType.ATTENDANCE_ABSENT,
                                NotificationChannel.WHATSAPP,
                                "ATT_ABSENT_WA:" + rec.getId() + ":" + parent.getId(),
                                userId,
                                parent.getMobileNumber(),
                                RecipientType.PARENT_GUARDIAN,
                                "SmartCampus Attendance Alert",
                                waPayload,
                                "ATTENDANCE_RECORD",
                                rec.getId(),
                                deadline
                        );
                    }
                }
            }

            if (userId != null) {
                checkAndNotifySubjectShortage(studentId, userId, session);
            }
        }
    }

    private void checkAndNotifySubjectShortage(UUID studentId, UUID userId, AttendanceSessionEntity session) {
        List<Object[]> rows = attendanceRecordRepository.aggregateBySubjectForStudent(
                studentId, session.getAcademicYear().getId(), session.getSemester().getId());
        for (Object[] row : rows) {
            UUID subId = (UUID) row[0];
            if (!subId.equals(session.getSubject().getId())) continue;
            long total = ((Number) row[3]).longValue();
            long present = row[4] != null ? ((Number) row[4]).longValue() : 0L;
            if (total > 0 && !AttendanceCalculator.meetsMinimumThresholdExact(present, total, vtuMinPercentage)) {
                BigDecimal pct = AttendanceCalculator.calculatePercentage((int) present, (int) total, 0);
                outboxService.enqueueInApp(
                        NotificationEventType.ATTENDANCE_SHORTAGE,
                        "ATT_SHORTAGE:" + studentId + ":" + subId + ":" + session.getId(),
                        userId,
                        "Attendance Shortage Alert: " + session.getSubject().getCode().value(),
                        "Your attendance in " + session.getSubject().getCode().value() + " is " + pct
                                + "% (" + present + "/" + total + "), below the VTU 85% minimum requirement.",
                        NotificationPriority.URGENT,
                        "/student/attendance",
                        "ATTENDANCE_SESSION",
                        session.getId(),
                        null
                );
            }
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishCorrectionEvent(
            NotificationEventType eventType,
            AttendanceCorrectionRequestEntity req,
            AttendanceSessionEntity session
    ) {
        String subjectCode = session.getSubject().getCode().value();
        if (eventType == NotificationEventType.ATTENDANCE_CORRECTION_REQUESTED) {
            userRepository.findByTeacherIdIn(List.of(session.getTeacher().getId())).stream().findFirst()
                    .ifPresent(tu -> outboxService.enqueueInApp(
                            eventType,
                            "CORR_REQ:" + req.getId(),
                            tu.getId(),
                            "Correction Request: " + subjectCode,
                            req.getStudent().getUsn().value() + " requested an ABSENT -> PRESENT correction for "
                                    + subjectCode + " (" + session.getClassDate() + ").",
                            NotificationPriority.HIGH,
                            "/teacher/attendance/corrections",
                            "CORRECTION_REQUEST",
                            req.getId(),
                            session.getOriginalSubmittedAt().plus(Duration.ofHours(24))
                    ));
            return;
        }

        UUID studentId = req.getStudent().getId();
        userRepository.findByStudentIdIn(List.of(studentId)).stream().findFirst()
                .ifPresent(su -> outboxService.enqueueInApp(
                        eventType,
                        "CORR_DECISION:" + eventType.name() + ":" + req.getId(),
                        su.getId(),
                        "Attendance Correction " + eventType.name().replace("ATTENDANCE_CORRECTION_", ""),
                        "Your attendance correction request for " + subjectCode + " (" + session.getClassDate() + ") is "
                                + eventType.name().replace("ATTENDANCE_CORRECTION_", "") + ".",
                        NotificationPriority.NORMAL,
                        "/student/attendance/corrections",
                        "CORRECTION_REQUEST",
                        req.getId(),
                        null
                ));
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishTimetablePublished(TimetableVersionEntity version, List<TimetableEntryEntity> entries) {
        publishTimetablePublished(version, entries, Set.of());
    }

    public void publishTimetablePublished(TimetableVersionEntity version, List<TimetableEntryEntity> entries, Set<UUID> extraTeacherIds) {
        String label = version.getDepartment().getCode().value()
                + " Sem " + version.getSemester().getSemesterNumber()
                + " Sec " + version.getSection().getSectionName()
                + " (v" + version.getVersionNumber() + ")";

        List<StudentEnrollmentEntity> enrollments = enrollmentRepository.findEligibleRosterForSectionOnDate(
                version.getSection().getId(), version.getEffectiveFrom());
        List<UUID> studentIds = enrollments.stream().map(e -> e.getStudent().getId()).toList();
        for (UserEntity su : userRepository.findByStudentIdIn(studentIds)) {
            outboxService.enqueueInApp(
                    NotificationEventType.TIMETABLE_PUBLISHED,
                    "TT_PUB_ST:" + version.getId() + ":" + su.getId(),
                    su.getId(),
                    "Timetable Published: " + label,
                    "Your section timetable " + label + " is now published (effective " + version.getEffectiveFrom() + ").",
                    NotificationPriority.NORMAL,
                    "/student/timetable",
                    "TIMETABLE_VERSION",
                    version.getId(),
                    null
            );
        }

        Set<UUID> teacherIds = new HashSet<>();
        if (extraTeacherIds != null) {
            teacherIds.addAll(extraTeacherIds);
        }
        for (TimetableEntryEntity e : entries) {
            if (e.getFacultyAssignment() != null && e.getFacultyAssignment().getTeacher() != null) {
                teacherIds.add(e.getFacultyAssignment().getTeacher().getId());
            }
        }
        if (!teacherIds.isEmpty()) {
            for (UserEntity tu : userRepository.findByTeacherIdIn(teacherIds)) {
                outboxService.enqueueInApp(
                        NotificationEventType.TIMETABLE_PUBLISHED,
                        "TT_PUB_TR:" + version.getId() + ":" + tu.getId(),
                        tu.getId(),
                        "Teaching Timetable Published: " + label,
                        "A timetable affecting your teaching assignments (" + label + ") has been published.",
                        NotificationPriority.NORMAL,
                        "/teacher/timetable",
                        "TIMETABLE_VERSION",
                        version.getId(),
                        null
                );
            }
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishMarksPublished(AssessmentEntity assessment, List<AssessmentMarkEntity> marks) {
        List<UUID> studentIds = marks.stream().map(m -> m.getStudent().getId()).toList();
        Map<UUID, UUID> studentUserMap = new HashMap<>();
        for (UserEntity u : userRepository.findByStudentIdIn(studentIds)) {
            studentUserMap.put(u.getStudentId(), u.getId());
        }

        String title = "Marks Published: " + assessment.getSubject().getCode().value() + " — " + assessment.getAssessmentTitle();
        for (AssessmentMarkEntity mark : marks) {
            UUID userId = studentUserMap.get(mark.getStudent().getId());
            if (userId == null) continue;
            outboxService.enqueueInApp(
                    NotificationEventType.INTERNAL_MARKS_PUBLISHED,
                    "MARKS_PUB:" + assessment.getId() + ":" + mark.getId(),
                    userId,
                    title,
                    "Your result for " + assessment.getAssessmentTitle() + " (" + assessment.getSubject().getCode().value()
                            + ") has been published.",
                    NotificationPriority.NORMAL,
                    "/student/marks",
                    "ASSESSMENT",
                    assessment.getId(),
                    null
            );
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishClassAdjustmentRequested(ClassAdjustmentRequestEntity req) {
        List<UserEntity> recUsers = userRepository.findByTeacherIdIn(List.of(req.getReceivingTeacher().getId()));
        String reqName = req.getRequestingTeacher().getFirstName() + " " + req.getRequestingTeacher().getLastName();
        String subj = req.getSourceEntry().getSubject().getCode().value();
        for (UserEntity u : recUsers) {
            outboxService.enqueueInApp(
                    NotificationEventType.CLASS_ADJUSTMENT_REQUESTED,
                    "ADJ_REQ:" + req.getId() + ":" + u.getId(),
                    u.getId(),
                    "Class Adjustment Request (" + req.getAdjustmentType() + ")",
                    reqName + " requested a " + req.getAdjustmentType().name().replace('_', ' ').toLowerCase()
                            + " for " + subj + " on " + req.getSourceDate() + " (P" + req.getSourceEntry().getPeriod().getPeriodNumber() + ").",
                    NotificationPriority.HIGH,
                    "/teacher/adjustments",
                    "CLASS_ADJUSTMENT",
                    req.getId(),
                    null
            );
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishClassAdjustmentAccepted(ClassAdjustmentRequestEntity req) {
        String subj = req.getSourceEntry().getSubject().getCode().value();
        String msg = "Class adjustment (" + req.getAdjustmentType().name().replace('_', ' ').toLowerCase()
                + ") for " + subj + " on " + req.getSourceDate() + " has been ACCEPTED.";
        for (UserEntity u : userRepository.findByTeacherIdIn(
                List.of(req.getRequestingTeacher().getId(), req.getReceivingTeacher().getId()))) {
            outboxService.enqueueInApp(
                    NotificationEventType.CLASS_ADJUSTMENT_ACCEPTED,
                    "ADJ_ACC_TR:" + req.getId() + ":" + u.getId(),
                    u.getId(),
                    "Class Adjustment Accepted: " + subj,
                    msg,
                    NotificationPriority.NORMAL,
                    "/teacher/timetable",
                    "CLASS_ADJUSTMENT",
                    req.getId(),
                    null
            );
        }

        UUID sectionId = req.getSourceEntry().getTimetableVersion().getSection().getId();
        List<UUID> studentIds = enrollmentRepository.findEligibleRosterForSectionOnDate(sectionId, req.getSourceDate()).stream()
                .map(e -> e.getStudent().getId())
                .distinct()
                .toList();
        if (!studentIds.isEmpty()) {
            String covName = req.getReceivingTeacher().getFirstName() + " " + req.getReceivingTeacher().getLastName();
            String effSubj = req.getProposedSubject() != null ? req.getProposedSubject().getCode().value() : subj;
            for (UserEntity su : userRepository.findByStudentIdIn(studentIds)) {
                outboxService.enqueueInApp(
                        NotificationEventType.TIMETABLE_UPDATED,
                        "ADJ_ACC_ST:" + req.getId() + ":" + su.getId(),
                        su.getId(),
                        "Schedule Update (" + req.getSourceDate() + ")",
                        "Period " + req.getSourceEntry().getPeriod().getPeriodNumber() + " on " + req.getSourceDate()
                                + " updated: " + effSubj + " with " + covName + ".",
                        NotificationPriority.NORMAL,
                        "/student/timetable",
                        "CLASS_ADJUSTMENT",
                        req.getId(),
                        null
                );
            }
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishClassAdjustmentRejected(ClassAdjustmentRequestEntity req) {
        String subj = req.getSourceEntry().getSubject().getCode().value();
        for (UserEntity u : userRepository.findByTeacherIdIn(List.of(req.getRequestingTeacher().getId()))) {
            outboxService.enqueueInApp(
                    NotificationEventType.CLASS_ADJUSTMENT_REJECTED,
                    "ADJ_REJ:" + req.getId() + ":" + u.getId(),
                    u.getId(),
                    "Class Adjustment Rejected: " + subj,
                    "Your " + req.getAdjustmentType().name().replace('_', ' ').toLowerCase()
                            + " request for " + subj + " on " + req.getSourceDate() + " was rejected.",
                    NotificationPriority.NORMAL,
                    "/teacher/adjustments",
                    "CLASS_ADJUSTMENT",
                    req.getId(),
                    null
            );
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void publishClassAdjustmentCancelled(ClassAdjustmentRequestEntity req) {
        String subj = req.getSourceEntry().getSubject().getCode().value();
        for (UserEntity u : userRepository.findByTeacherIdIn(List.of(req.getReceivingTeacher().getId()))) {
            outboxService.enqueueInApp(
                    NotificationEventType.CLASS_ADJUSTMENT_CANCELLED,
                    "ADJ_CAN:" + req.getId() + ":" + u.getId(),
                    u.getId(),
                    "Class Adjustment Withdrawn: " + subj,
                    "The pending class adjustment request for " + subj + " on " + req.getSourceDate() + " was withdrawn.",
                    NotificationPriority.LOW,
                    "/teacher/adjustments",
                    "CLASS_ADJUSTMENT",
                    req.getId(),
                    null
            );
        }
    }

    private String resolveUserDisplayName(UserEntity user) {
        if (user.getStudentId() != null) {
            return studentRepository.findById(user.getStudentId())
                    .map(s -> (s.getFirstName() + " " + s.getLastName()).trim())
                    .orElse(user.getLoginIdentifier());
        }
        if (user.getTeacherId() != null) {
            return teacherRepository.findById(user.getTeacherId())
                    .map(t -> (t.getFirstName() + " " + t.getLastName()).trim())
                    .orElse(user.getLoginIdentifier());
        }
        return user.getLoginIdentifier();
    }

    private String resolveUserEmail(UserEntity user) {
        if (user.getStudentId() != null) {
            return studentRepository.findById(user.getStudentId())
                    .map(s -> s.getEmail() != null ? s.getEmail().value() : null)
                    .orElse(null);
        }
        if (user.getTeacherId() != null) {
            return teacherRepository.findById(user.getTeacherId())
                    .map(t -> t.getEmail() != null ? t.getEmail().value() : null)
                    .orElse(null);
        }
        return user.getEmail();
    }
}
