package com.smartcampus.notification.service;

import com.smartcampus.auth.domain.AccountStatus;
import com.smartcampus.auth.persistence.entity.UserEntity;
import com.smartcampus.auth.persistence.repository.UserJpaRepository;
import com.smartcampus.common.persistence.entity.SectionEntity;
import com.smartcampus.common.persistence.entity.SemesterEntity;
import com.smartcampus.common.persistence.repository.SectionJpaRepository;
import com.smartcampus.common.persistence.repository.SemesterJpaRepository;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import com.smartcampus.department.persistence.repository.DepartmentJpaRepository;
import com.smartcampus.notification.domain.AnnouncementScope;
import com.smartcampus.notification.domain.AnnouncementStatus;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.dto.NotificationDtos.AnnouncementDto;
import com.smartcampus.notification.dto.NotificationDtos.CreateAnnouncementRequest;
import com.smartcampus.notification.dto.NotificationDtos.UpdateAnnouncementRequest;
import com.smartcampus.notification.persistence.entity.CampusAnnouncementEntity;
import com.smartcampus.notification.persistence.entity.NotificationAuditLogEntity;
import com.smartcampus.notification.persistence.repository.CampusAnnouncementJpaRepository;
import com.smartcampus.notification.persistence.repository.NotificationAuditLogJpaRepository;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.teacher.persistence.repository.FacultyAssignmentJpaRepository;
import com.smartcampus.teacher.persistence.repository.TeacherJpaRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AnnouncementService {

    private final CampusAnnouncementJpaRepository announcementRepository;
    private final DepartmentJpaRepository departmentRepository;
    private final SemesterJpaRepository semesterRepository;
    private final SectionJpaRepository sectionRepository;
    private final UserJpaRepository userRepository;
    private final StudentEnrollmentJpaRepository enrollmentRepository;
    private final FacultyAssignmentJpaRepository assignmentRepository;
    private final TeacherJpaRepository teacherRepository;
    private final NotificationOutboxService outboxService;
    private final NotificationAuditLogJpaRepository auditLogRepository;
    private final Clock clock;

    public AnnouncementService(
            CampusAnnouncementJpaRepository announcementRepository,
            DepartmentJpaRepository departmentRepository,
            SemesterJpaRepository semesterRepository,
            SectionJpaRepository sectionRepository,
            UserJpaRepository userRepository,
            StudentEnrollmentJpaRepository enrollmentRepository,
            FacultyAssignmentJpaRepository assignmentRepository,
            TeacherJpaRepository teacherRepository,
            NotificationOutboxService outboxService,
            NotificationAuditLogJpaRepository auditLogRepository,
            Clock clock
    ) {
        this.announcementRepository = announcementRepository;
        this.departmentRepository = departmentRepository;
        this.semesterRepository = semesterRepository;
        this.sectionRepository = sectionRepository;
        this.userRepository = userRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.teacherRepository = teacherRepository;
        this.outboxService = outboxService;
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<AnnouncementDto> listAnnouncements(int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        return announcementRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toDto);
    }

    @Transactional
    public AnnouncementDto createAnnouncement(CreateAnnouncementRequest req, String adminActor) {
        DepartmentEntity dept = req.departmentId() != null
                ? departmentRepository.findById(req.departmentId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"))
                : null;
        SemesterEntity sem = req.semesterId() != null
                ? semesterRepository.findById(req.semesterId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Semester not found"))
                : null;
        SectionEntity sec = req.sectionId() != null
                ? sectionRepository.findById(req.sectionId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"))
                : null;

        validateScope(req.targetScope(), dept, sem, sec);

        CampusAnnouncementEntity entity = new CampusAnnouncementEntity(
                UUID.randomUUID(),
                req.title().trim(),
                req.message().trim(),
                req.priority(),
                req.targetScope(),
                dept,
                sem,
                sec,
                req.scheduledPublishAt(),
                req.expiresAt(),
                adminActor
        );
        announcementRepository.save(entity);
        return toDto(entity);
    }

    @Transactional
    public AnnouncementDto updateDraft(UUID id, UpdateAnnouncementRequest req) {
        CampusAnnouncementEntity entity = announcementRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found"));
        if (entity.getAnnouncementStatus() == AnnouncementStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Published announcements cannot be edited");
        }
        entity.updateDraft(req.title().trim(), req.message().trim(), req.priority(), req.scheduledPublishAt(), req.expiresAt());
        announcementRepository.save(entity);
        return toDto(entity);
    }

    @Transactional
    public AnnouncementDto publishAnnouncement(UUID id, String adminActor) {
        CampusAnnouncementEntity entity = announcementRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found"));
        if (entity.getAnnouncementStatus() == AnnouncementStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Announcement has already been published");
        }
        Set<UUID> recipientUserIds = resolveTargetUsers(entity);
        Instant now = clock.instant();
        for (UUID userId : recipientUserIds) {
            outboxService.enqueueInApp(
                    NotificationEventType.CAMPUS_ANNOUNCEMENT,
                    "ANN:" + entity.getId() + ":" + userId,
                    userId,
                    entity.getTitle(),
                    entity.getMessage(),
                    entity.getPriority(),
                    null,
                    "ANNOUNCEMENT",
                    entity.getId(),
                    entity.getExpiresAt()
            );
        }
        entity.publish(adminActor, recipientUserIds.size(), now);
        announcementRepository.save(entity);

        auditLogRepository.save(new NotificationAuditLogEntity(
                UUID.randomUUID(),
                adminActor,
                "ANNOUNCEMENT_PUBLISHED",
                entity.getId(),
                "Published announcement '" + entity.getTitle() + "' to " + recipientUserIds.size() + " recipient(s)",
                now
        ));
        return toDto(entity);
    }

    @Scheduled(fixedDelay = 30000)
    @Transactional
    public void publishDueScheduled() {
        List<CampusAnnouncementEntity> due = announcementRepository.findDueScheduledAnnouncements(clock.instant());
        for (CampusAnnouncementEntity ann : due) {
            publishAnnouncement(ann.getId(), "SYSTEM_SCHEDULER");
        }
    }

    private Set<UUID> resolveTargetUsers(CampusAnnouncementEntity entity) {
        Set<UUID> userIds = new HashSet<>();
        List<UserEntity> allActive = userRepository.findAll().stream()
                .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                .toList();

        switch (entity.getTargetScope()) {
            case ALL_USERS -> allActive.forEach(u -> userIds.add(u.getId()));
            case ALL_STUDENTS -> allActive.stream()
                    .filter(u -> u.getStudentId() != null)
                    .forEach(u -> userIds.add(u.getId()));
            case ALL_TEACHERS -> allActive.stream()
                    .filter(u -> u.getTeacherId() != null)
                    .forEach(u -> userIds.add(u.getId()));
            case DEPARTMENT -> {
                UUID deptId = entity.getDepartment().getId();
                Set<UUID> studentIds = new HashSet<>();
                for (StudentEnrollmentEntity se : enrollmentRepository.findAll()) {
                    if (se.isActive() && se.getDepartment().getId().equals(deptId)) {
                        studentIds.add(se.getStudent().getId());
                    }
                }
                Set<UUID> teacherIds = new HashSet<>();
                for (TeacherEntity t : teacherRepository.findAll()) {
                    if (t.getDepartment().getId().equals(deptId)) {
                        teacherIds.add(t.getId());
                    }
                }
                userRepository.findByStudentIdIn(studentIds).stream()
                        .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                        .forEach(u -> userIds.add(u.getId()));
                userRepository.findByTeacherIdIn(teacherIds).stream()
                        .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                        .forEach(u -> userIds.add(u.getId()));
            }
            case SEMESTER -> {
                UUID semId = entity.getSemester().getId();
                Set<UUID> studentIds = new HashSet<>();
                for (StudentEnrollmentEntity se : enrollmentRepository.findAll()) {
                    if (se.isActive() && se.getSemester().getId().equals(semId)) {
                        studentIds.add(se.getStudent().getId());
                    }
                }
                userRepository.findByStudentIdIn(studentIds).stream()
                        .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                        .forEach(u -> userIds.add(u.getId()));
            }
            case SECTION -> {
                UUID secId = entity.getSection().getId();
                Set<UUID> studentIds = new HashSet<>();
                for (StudentEnrollmentEntity se : enrollmentRepository.findAll()) {
                    if (se.isActive() && se.getSection().getId().equals(secId)) {
                        studentIds.add(se.getStudent().getId());
                    }
                }
                Set<UUID> teacherIds = new HashSet<>();
                for (FacultyAssignmentEntity fa : assignmentRepository.findBySectionIdAndActiveTrue(secId)) {
                    teacherIds.add(fa.getTeacher().getId());
                }
                userRepository.findByStudentIdIn(studentIds).stream()
                        .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                        .forEach(u -> userIds.add(u.getId()));
                userRepository.findByTeacherIdIn(teacherIds).stream()
                        .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                        .forEach(u -> userIds.add(u.getId()));
            }
        }
        return userIds;
    }

    private void validateScope(AnnouncementScope scope, DepartmentEntity dept, SemesterEntity sem, SectionEntity sec) {
        if (scope == AnnouncementScope.DEPARTMENT && dept == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "departmentId is required for DEPARTMENT scope");
        }
        if (scope == AnnouncementScope.SEMESTER && sem == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "semesterId is required for SEMESTER scope");
        }
        if (scope == AnnouncementScope.SECTION && sec == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sectionId is required for SECTION scope");
        }
    }

    private AnnouncementDto toDto(CampusAnnouncementEntity a) {
        return new AnnouncementDto(
                a.getId(),
                a.getTitle(),
                a.getMessage(),
                a.getPriority(),
                a.getTargetScope(),
                a.getDepartment() != null ? a.getDepartment().getId() : null,
                a.getDepartment() != null ? a.getDepartment().getCode().value() : null,
                a.getSemester() != null ? a.getSemester().getId() : null,
                a.getSemester() != null ? (int) a.getSemester().getSemesterNumber() : null,
                a.getSection() != null ? a.getSection().getId() : null,
                a.getSection() != null ? a.getSection().getSectionName() : null,
                a.getAnnouncementStatus(),
                a.getScheduledPublishAt(),
                a.getExpiresAt(),
                a.getRecipientCount(),
                a.getCreatedBy(),
                a.getPublishedBy(),
                a.getPublishedAt(),
                a.getCreatedAt()
        );
    }
}
