package com.smartcampus.attendance.service;

import com.smartcampus.attendance.domain.AttendanceSessionStatus;
import com.smartcampus.attendance.dto.AttendanceDtos.AttendanceRosterStudentDto;
import com.smartcampus.attendance.dto.AttendanceDtos.AttendanceSessionDetailDto;
import com.smartcampus.attendance.dto.AttendanceDtos.AttendanceSessionSummaryDto;
import com.smartcampus.attendance.dto.AttendanceDtos.CreateSessionRequest;
import com.smartcampus.attendance.dto.AttendanceDtos.EligibleClassDto;
import com.smartcampus.attendance.dto.AttendanceDtos.StudentAttendanceMarkDto;
import com.smartcampus.attendance.dto.AttendanceDtos.SubmitAttendanceRequest;
import com.smartcampus.attendance.dto.AttendanceDtos.UpdateDraftRequest;
import com.smartcampus.attendance.persistence.entity.AttendanceRecordEntity;
import com.smartcampus.attendance.persistence.entity.AttendanceSessionEntity;
import com.smartcampus.attendance.persistence.repository.AttendanceRecordJpaRepository;
import com.smartcampus.attendance.persistence.repository.AttendanceSessionJpaRepository;
import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.domain.AttendanceStatus;
import com.smartcampus.common.util.AttendanceDeadlinePreview;
import com.smartcampus.notification.service.AcademicNotificationEventPublisher;
import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.TimetableStatus;
import com.smartcampus.timetable.persistence.entity.TimetableDateOverrideEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import com.smartcampus.timetable.persistence.repository.TimetableDateOverrideJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Manages timetable-linked attendance session eligibility, draft registers,
 * and atomic submission with immutable {@code originalSubmittedAt} timestamps.
 */
@Service
public class AttendanceSessionService {

    private final AttendanceSessionJpaRepository sessionRepository;
    private final AttendanceRecordJpaRepository recordRepository;
    private final TimetableEntryJpaRepository timetableEntryRepository;
    private final TimetableDateOverrideJpaRepository overrideRepository;
    private final StudentEnrollmentJpaRepository enrollmentRepository;
    private final AuthAuditService auditService;
    private final AcademicNotificationEventPublisher eventPublisher;
    private final Clock clock;
    private final ZoneId campusZone;
    private final int allowLateInitialDays;

    public AttendanceSessionService(
            AttendanceSessionJpaRepository sessionRepository,
            AttendanceRecordJpaRepository recordRepository,
            TimetableEntryJpaRepository timetableEntryRepository,
            TimetableDateOverrideJpaRepository overrideRepository,
            StudentEnrollmentJpaRepository enrollmentRepository,
            AuthAuditService auditService,
            AcademicNotificationEventPublisher eventPublisher,
            Clock clock,
            @Value("${smartcampus.campus.timezone:Asia/Kolkata}") String timezone,
            @Value("${smartcampus.attendance.allow-late-initial-days:7}") int allowLateInitialDays
    ) {
        this.sessionRepository = sessionRepository;
        this.recordRepository = recordRepository;
        this.timetableEntryRepository = timetableEntryRepository;
        this.overrideRepository = overrideRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.campusZone = ZoneId.of(timezone);
        this.allowLateInitialDays = Math.max(0, allowLateInitialDays);
    }

    @Transactional(readOnly = true)
    public List<EligibleClassDto> getEligibleClasses(UUID teacherId, LocalDate requestedDate) {
        ZonedDateTime nowZoned = ZonedDateTime.now(clock).withZoneSameInstant(campusZone);
        LocalDate today = nowZoned.toLocalDate();
        LocalTime nowTime = nowZoned.toLocalTime();
        LocalDate targetDate = requestedDate != null ? requestedDate : today;

        if (targetDate.isAfter(today)) {
            return List.of();
        }
        if (targetDate.isBefore(today.minusDays(allowLateInitialDays))) {
            return List.of();
        }

        List<TimetableEntryEntity> entries = timetableEntryRepository
                .findPublishedForTeacherInDateRange(teacherId, targetDate, targetDate);
        List<TimetableDateOverrideEntity> teacherOverrides = overrideRepository
                .findActiveForEffectiveTeacherOnDate(teacherId, targetDate);
        Map<UUID, TimetableDateOverrideEntity> overrideByEntryId = new HashMap<>();
        for (TimetableDateOverrideEntity ov : teacherOverrides) {
            overrideByEntryId.put(ov.getOriginalEntry().getId(), ov);
        }

        List<EligibleClassDto> result = new java.util.ArrayList<>();
        Set<UUID> seenEntryIds = new HashSet<>();

        for (TimetableEntryEntity e : entries) {
            if (e.getDayOfWeek() != targetDate.getDayOfWeek() || e.getPeriod().getPeriodType() != PeriodType.TEACHING) {
                continue;
            }
            TimetableDateOverrideEntity ov = overrideRepository
                    .findByOriginalEntryIdAndOverrideDateAndActiveTrue(e.getId(), targetDate)
                    .orElse(null);
            if (ov != null && !ov.getEffectiveTeacher().getId().equals(teacherId)) {
                continue;
            }
            LocalTime start = ov != null ? ov.getEffectiveStartTime() : e.getStartTime();
            LocalTime end = ov != null ? ov.getEffectiveEndTime() : e.getEndTime();
            if (targetDate.equals(today) && nowTime.isBefore(start)) {
                continue;
            }
            seenEntryIds.add(e.getId());
            TimetableVersionEntity tv = e.getTimetableVersion();
            int rosterCount = enrollmentRepository
                    .findEligibleRosterForSectionOnDate(tv.getSection().getId(), targetDate).size();
            AttendanceSessionEntity existing = sessionRepository
                    .findByTimetableEntryIdAndClassDate(e.getId(), targetDate)
                    .orElse(null);
            result.add(new EligibleClassDto(
                    e.getId(),
                    tv.getId(),
                    targetDate,
                    e.getDayOfWeek(),
                    ov != null ? ov.getEffectivePeriod().getPeriodNumber() : e.getPeriod().getPeriodNumber(),
                    ov != null ? ov.getEffectivePeriod().getLabel() : e.getPeriod().getLabel(),
                    start,
                    end,
                    tv.getDepartment().getCode().value(),
                    tv.getSemester().getSemesterNumber(),
                    tv.getSection().getSectionName(),
                    ov != null ? ov.getEffectiveSubject().getCode().value() : e.getSubject().getCode().value(),
                    ov != null ? ov.getEffectiveSubject().getName() : e.getSubject().getName(),
                    ov != null ? ov.getEffectiveClassroom().getRoomCode() : e.getClassroom().getRoomCode(),
                    rosterCount,
                    existing != null ? existing.getId() : null,
                    existing != null ? existing.getSessionStatus() : null
            ));
        }

        // Add incoming covered/exchanged/substituted classes for this teacher
        for (TimetableDateOverrideEntity ov : teacherOverrides) {
            TimetableEntryEntity e = ov.getOriginalEntry();
            if (seenEntryIds.contains(e.getId())) continue;
            if (targetDate.equals(today) && nowTime.isBefore(ov.getEffectiveStartTime())) continue;
            TimetableVersionEntity tv = e.getTimetableVersion();
            int rosterCount = enrollmentRepository
                    .findEligibleRosterForSectionOnDate(tv.getSection().getId(), targetDate).size();
            AttendanceSessionEntity existing = sessionRepository
                    .findByTimetableEntryIdAndClassDate(e.getId(), targetDate)
                    .orElse(null);
            result.add(new EligibleClassDto(
                    e.getId(),
                    tv.getId(),
                    targetDate,
                    ov.getOverrideDate().getDayOfWeek(),
                    ov.getEffectivePeriod().getPeriodNumber(),
                    ov.getEffectivePeriod().getLabel(),
                    ov.getEffectiveStartTime(),
                    ov.getEffectiveEndTime(),
                    tv.getDepartment().getCode().value(),
                    tv.getSemester().getSemesterNumber(),
                    tv.getSection().getSectionName(),
                    ov.getEffectiveSubject().getCode().value(),
                    ov.getEffectiveSubject().getName(),
                    ov.getEffectiveClassroom().getRoomCode(),
                    rosterCount,
                    existing != null ? existing.getId() : null,
                    existing != null ? existing.getSessionStatus() : null
            ));
        }

        return result;
    }

    @Transactional
    public AttendanceSessionDetailDto openOrCreateSession(
            CreateSessionRequest req,
            UUID teacherId,
            String lecturerIdentifier
    ) {
        TimetableEntryEntity entry = timetableEntryRepository.findById(req.timetableEntryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timetable entry not found"));

        TimetableDateOverrideEntity ov = overrideRepository
                .findByOriginalEntryIdAndOverrideDateAndActiveTrue(entry.getId(), req.classDate())
                .orElse(null);
        validateTimetableEligibility(entry, ov, req.classDate(), teacherId);

        AttendanceSessionEntity existing = sessionRepository
                .findByTimetableEntryIdAndClassDate(entry.getId(), req.classDate())
                .orElse(null);
        if (existing != null) {
            return buildDetail(existing);
        }

        TimetableVersionEntity tv = entry.getTimetableVersion();
        List<StudentEnrollmentEntity> roster = enrollmentRepository
                .findEligibleRosterForSectionOnDate(tv.getSection().getId(), req.classDate());
        if (roster.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No active enrolled students found for this section on " + req.classDate());
        }

        AttendanceSessionEntity session = sessionRepository.save(new AttendanceSessionEntity(
                UUID.randomUUID(),
                entry,
                req.classDate(),
                tv.getAcademicYear(),
                tv.getDepartment(),
                tv.getSemester(),
                tv.getSection(),
                ov != null ? ov.getEffectiveSubject() : entry.getSubject(),
                ov != null && ov.getEffectiveFacultyAssignment() != null
                        ? ov.getEffectiveFacultyAssignment() : entry.getFacultyAssignment(),
                ov != null ? ov.getEffectiveTeacher() : entry.getFacultyAssignment().getTeacher(),
                ov != null ? ov.getEffectiveStartTime() : entry.getStartTime(),
                ov != null ? ov.getEffectiveEndTime() : entry.getEndTime()
        ));

        for (StudentEnrollmentEntity en : roster) {
            recordRepository.save(new AttendanceRecordEntity(
                    UUID.randomUUID(),
                    session,
                    en.getStudent(),
                    en
            ));
        }

        auditService.record(lecturerIdentifier, session.getId(), "ATTENDANCE_DRAFT_CREATED", "SUCCESS",
                entry.getSubject().getCode().value() + " " + req.classDate());
        return buildDetail(session);
    }

    @Transactional(readOnly = true)
    public Page<AttendanceSessionSummaryDto> listTeacherSessions(
            UUID teacherId,
            AttendanceSessionStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size
    ) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by("classDate").descending().and(Sort.by("scheduledStartTime").descending())
        );
        return sessionRepository.findByTeacherFiltered(teacherId, status, fromDate, toDate, pageable)
                .map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public AttendanceSessionDetailDto getTeacherSessionDetail(UUID sessionId, UUID teacherId) {
        AttendanceSessionEntity session = sessionRepository.findWithContextById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance session not found"));
        if (!session.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to access this attendance session");
        }
        return buildDetail(session);
    }

    @Transactional
    public AttendanceSessionDetailDto updateDraft(
            UUID sessionId,
            UpdateDraftRequest req,
            UUID teacherId,
            String lecturerIdentifier
    ) {
        AttendanceSessionEntity session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance session not found"));
        if (!session.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to modify this attendance session");
        }
        if (session.getSessionStatus() == AttendanceSessionStatus.SUBMITTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Submitted attendance is read-only and cannot be modified in Phase 7");
        }
        if (!req.version().equals(session.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance register was updated concurrently; refresh and retry");
        }

        List<AttendanceRecordEntity> records = recordRepository.findBySessionIdOrderByStudentUsnAsc(sessionId);
        applyMarks(records, req.marks(), false);
        recordRepository.saveAll(records);
        auditService.record(lecturerIdentifier, sessionId, "ATTENDANCE_DRAFT_UPDATED", "SUCCESS", "Updated " + req.marks().size() + " marks");
        return buildDetail(session);
    }

    @Transactional
    public AttendanceSessionDetailDto submitSession(
            UUID sessionId,
            SubmitAttendanceRequest req,
            UUID teacherId,
            String lecturerIdentifier
    ) {
        AttendanceSessionEntity session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance session not found"));
        if (!session.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to submit this attendance session");
        }
        if (session.getSessionStatus() == AttendanceSessionStatus.SUBMITTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance has already been submitted for this session");
        }
        if (!req.version().equals(session.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance register was updated concurrently; refresh and retry");
        }

        TimetableDateOverrideEntity ov = overrideRepository
                .findByOriginalEntryIdAndOverrideDateAndActiveTrue(session.getTimetableEntry().getId(), session.getClassDate())
                .orElse(null);
        validateTimetableEligibility(session.getTimetableEntry(), ov, session.getClassDate(), teacherId);

        List<AttendanceRecordEntity> records = recordRepository.findBySessionIdOrderByStudentUsnAsc(sessionId);
        applyMarks(records, req.marks(), true);
        recordRepository.saveAllAndFlush(records);

        Instant submittedAtUtc = clock.instant();
        session.markSubmitted(lecturerIdentifier, submittedAtUtc);
        sessionRepository.save(session);
        eventPublisher.publishAttendanceSubmittedEvents(session, records);

        auditService.record(lecturerIdentifier, sessionId, "ATTENDANCE_SUBMITTED", "SUCCESS",
                session.getSubject().getCode().value() + " " + session.getClassDate()
                        + " (" + records.size() + " students)");
        return buildDetail(session);
    }

    private void applyMarks(
            List<AttendanceRecordEntity> rosterRecords,
            List<StudentAttendanceMarkDto> incomingMarks,
            boolean requireCompleteRoster
    ) {
        Map<UUID, AttendanceRecordEntity> byStudentId = new HashMap<>();
        for (AttendanceRecordEntity rec : rosterRecords) {
            byStudentId.put(rec.getStudent().getId(), rec);
        }

        Set<UUID> seen = new HashSet<>();
        Instant now = clock.instant();
        for (StudentAttendanceMarkDto mark : incomingMarks) {
            if (!seen.add(mark.studentId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate studentId in attendance payload: " + mark.studentId());
            }
            AttendanceRecordEntity rec = byStudentId.get(mark.studentId());
            if (rec == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student does not belong to this class roster: " + mark.studentId());
            }
            rec.setDraftStatus(mark.status(), now);
        }

        if (requireCompleteRoster) {
            long unmarked = rosterRecords.stream().filter(r -> r.getCurrentStatus() == null).count();
            if (unmarked > 0 || seen.size() != rosterRecords.size()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Every student in the roster must be marked PRESENT or ABSENT before submitting (" + unmarked + " unmarked)");
            }
        }
    }

    private void validateTimetableEligibility(
            TimetableEntryEntity entry,
            TimetableDateOverrideEntity ov,
            LocalDate classDate,
            UUID teacherId
    ) {
        TimetableVersionEntity tv = entry.getTimetableVersion();
        if (tv.getStatus() != TimetableStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance can only be marked for PUBLISHED timetables");
        }
        if (entry.getPeriod().getPeriodType() != PeriodType.TEACHING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attendance cannot be marked for break periods");
        }
        if (ov != null) {
            if (!ov.getEffectiveTeacher().getId().equals(teacherId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "This session was reassigned via an accepted class adjustment; only the covering lecturer can mark attendance");
            }
        } else if (!entry.getFacultyAssignment().getTeacher().getId().equals(teacherId)
                || !entry.getFacultyAssignment().isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not the assigned active lecturer for this class");
        }
        if (classDate.isBefore(tv.getEffectiveFrom()) || classDate.isAfter(tv.getEffectiveTo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class date is outside the timetable effective dates");
        }
        if (entry.getDayOfWeek() != classDate.getDayOfWeek()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class date weekday does not match the scheduled timetable day");
        }

        ZonedDateTime nowZoned = ZonedDateTime.now(clock).withZoneSameInstant(campusZone);
        LocalDate today = nowZoned.toLocalDate();
        LocalTime nowTime = nowZoned.toLocalTime();
        LocalTime effectiveStart = ov != null ? ov.getEffectiveStartTime() : entry.getStartTime();
        if (classDate.isAfter(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Future class attendance cannot be marked");
        }
        if (classDate.isBefore(today.minusDays(allowLateInitialDays))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Class date exceeds the configured " + allowLateInitialDays + "-day initial submission window");
        }
        if (classDate.equals(today) && nowTime.isBefore(effectiveStart)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attendance cannot be marked before the scheduled class start time");
        }
    }

    public AttendanceSessionDetailDto buildDetail(AttendanceSessionEntity session) {
        List<AttendanceRecordEntity> records = recordRepository.findBySessionIdOrderByStudentUsnAsc(session.getId());
        List<AttendanceRosterStudentDto> roster = records.stream()
                .map(r -> new AttendanceRosterStudentDto(
                        r.getId(),
                        r.getStudent().getId(),
                        r.getStudent().getUsn().value(),
                        r.getStudent().getFirstName() + " " + r.getStudent().getLastName(),
                        r.getOriginalStatus(),
                        r.getCurrentStatus(),
                        r.getOriginalMarkedAt()
                ))
                .toList();
        return new AttendanceSessionDetailDto(toSummary(session, records), roster);
    }

    public AttendanceSessionSummaryDto toSummary(AttendanceSessionEntity s) {
        return toSummary(s, recordRepository.findBySessionIdOrderByStudentUsnAsc(s.getId()));
    }

    private AttendanceSessionSummaryDto toSummary(AttendanceSessionEntity s, List<AttendanceRecordEntity> records) {
        long present = records.stream().filter(r -> r.getCurrentStatus() == AttendanceStatus.PRESENT).count();
        long absent = records.stream().filter(r -> r.getCurrentStatus() == AttendanceStatus.ABSENT).count();
        long unmarked = records.size() - present - absent;
        Instant deadline = s.getOriginalSubmittedAt() != null
                ? AttendanceDeadlinePreview.computeLockInstant(s.getOriginalSubmittedAt())
                : null;

        return new AttendanceSessionSummaryDto(
                s.getId(),
                s.getTimetableEntry().getId(),
                s.getClassDate(),
                s.getAcademicYear().getYearLabel(),
                s.getDepartment().getCode().value(),
                s.getSemester().getSemesterNumber(),
                s.getSection().getSectionName(),
                s.getSubject().getCode().value(),
                s.getSubject().getName(),
                s.getTeacher().getFirstName() + " " + s.getTeacher().getLastName(),
                s.getTeacher().getFacultyId().value(),
                s.getScheduledStartTime(),
                s.getScheduledEndTime(),
                s.getSessionStatus(),
                s.getOriginalSubmittedAt(),
                deadline,
                s.getSubmittedBy(),
                s.getVersion() != null ? s.getVersion() : 0L,
                records.size(),
                present,
                absent,
                unmarked
        );
    }
}
