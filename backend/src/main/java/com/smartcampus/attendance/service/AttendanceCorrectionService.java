package com.smartcampus.attendance.service;

import com.smartcampus.attendance.domain.AttendanceSessionStatus;
import com.smartcampus.attendance.domain.CorrectionOrigin;
import com.smartcampus.attendance.domain.CorrectionRequestStatus;
import com.smartcampus.attendance.dto.AttendanceCorrectionDtos.AdminCorrectionOverviewDto;
import com.smartcampus.attendance.dto.AttendanceCorrectionDtos.CorrectionAuditViewDto;
import com.smartcampus.attendance.dto.AttendanceCorrectionDtos.CorrectionRequestViewDto;
import com.smartcampus.attendance.dto.AttendanceCorrectionDtos.CreateCorrectionRequestDto;
import com.smartcampus.attendance.persistence.entity.AttendanceCorrectionAuditEntity;
import com.smartcampus.attendance.persistence.entity.AttendanceCorrectionRequestEntity;
import com.smartcampus.attendance.persistence.entity.AttendanceRecordEntity;
import com.smartcampus.attendance.persistence.entity.AttendanceSessionEntity;
import com.smartcampus.attendance.persistence.repository.AttendanceCorrectionAuditJpaRepository;
import com.smartcampus.attendance.persistence.repository.AttendanceCorrectionRequestJpaRepository;
import com.smartcampus.attendance.persistence.repository.AttendanceRecordJpaRepository;
import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.domain.AttendanceStatus;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.common.util.AttendanceDeadlinePreview;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.service.AcademicNotificationEventPublisher;
import com.smartcampus.timetable.service.TimetableImportService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Enforces the strict 24-hour lecturer-only ABSENT -> PRESENT attendance correction policy,
 * permanent locking at and after {@code originalSubmittedAt + 24h}, and append-only audit logging.
 */
@Service
public class AttendanceCorrectionService {

    private final AttendanceRecordJpaRepository recordRepository;
    private final AttendanceCorrectionRequestJpaRepository requestRepository;
    private final AttendanceCorrectionAuditJpaRepository auditRepository;
    private final AuthAuditService auditService;
    private final TimetableImportService importService;
    private final AcademicNotificationEventPublisher eventPublisher;
    private final Clock clock;

    public AttendanceCorrectionService(
            AttendanceRecordJpaRepository recordRepository,
            AttendanceCorrectionRequestJpaRepository requestRepository,
            AttendanceCorrectionAuditJpaRepository auditRepository,
            AuthAuditService auditService,
            TimetableImportService importService,
            AcademicNotificationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.recordRepository = recordRepository;
        this.requestRepository = requestRepository;
        this.auditRepository = auditRepository;
        this.auditService = auditService;
        this.importService = importService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public CorrectionRequestViewDto createStudentRequest(
            UUID studentId,
            String studentUsername,
            CreateCorrectionRequestDto req
    ) {
        String explanation = req.explanation() != null ? req.explanation().trim() : "";
        if (explanation.isEmpty() || explanation.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Explanation must be between 1 and 500 characters");
        }

        AttendanceRecordEntity record = recordRepository.findByIdForUpdate(req.attendanceRecordId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance record not found"));

        if (!record.getStudent().getId().equals(studentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only request corrections for your own attendance");
        }

        AttendanceSessionEntity session = record.getSession();
        if (session.getSessionStatus() != AttendanceSessionStatus.SUBMITTED || session.getOriginalSubmittedAt() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance session is not submitted");
        }
        if (record.getCurrentStatus() != AttendanceStatus.ABSENT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only ABSENT attendance records are eligible for correction");
        }
        if (auditRepository.existsByAttendanceRecordId(record.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This attendance record has already been corrected");
        }
        if (!AttendanceDeadlinePreview.isCorrectionAllowed(session.getOriginalSubmittedAt(), clock)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Correction window has expired; attendance is permanently locked");
        }
        if (requestRepository.existsByAttendanceRecordIdAndRequestStatus(record.getId(), CorrectionRequestStatus.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A pending correction request already exists for this record");
        }

        AttendanceCorrectionRequestEntity saved = requestRepository.save(new AttendanceCorrectionRequestEntity(
                UUID.randomUUID(), record, record.getStudent(), explanation));
        eventPublisher.publishCorrectionEvent(NotificationEventType.ATTENDANCE_CORRECTION_REQUESTED, saved, session);
        auditService.record(studentUsername, saved.getId(), "CORRECTION_REQUEST_CREATED", "SUCCESS",
                session.getSubject().getCode().value() + " " + session.getClassDate());
        return toRequestView(saved);
    }

    @Transactional
    public CorrectionAuditViewDto approveRequest(
            UUID requestId,
            UUID teacherId,
            String lecturerUsername,
            String reason
    ) {
        AttendanceCorrectionRequestEntity request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Correction request not found"));

        if (request.getRequestStatus() != CorrectionRequestStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only PENDING correction requests can be approved");
        }

        return correctAbsentToPresent(
                request.getAttendanceRecord().getId(),
                teacherId,
                lecturerUsername,
                reason,
                request.getId(),
                CorrectionOrigin.STUDENT_REQUEST
        );
    }

    @Transactional
    public CorrectionRequestViewDto rejectRequest(
            UUID requestId,
            UUID teacherId,
            String lecturerUsername,
            String rawReason
    ) {
        String reason = rawReason != null ? rawReason.trim() : "";
        if (reason.isEmpty() || reason.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decision reason must be between 1 and 500 characters");
        }

        AttendanceCorrectionRequestEntity request = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Correction request not found"));

        AttendanceRecordEntity record = recordRepository.findByIdForUpdate(request.getAttendanceRecord().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance record not found"));
        AttendanceSessionEntity session = record.getSession();

        if (!session.getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the responsible lecturer can review this request");
        }
        if (request.getRequestStatus() != CorrectionRequestStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Request is no longer pending");
        }

        Instant now = clock.instant();
        if (!AttendanceDeadlinePreview.isCorrectionAllowed(session.getOriginalSubmittedAt(), clock)) {
            request.expire(now);
            requestRepository.save(request);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Correction window expired; request marked EXPIRED");
        }

        request.reject(session.getTeacher(), reason, now);
        requestRepository.save(request);
        eventPublisher.publishCorrectionEvent(NotificationEventType.ATTENDANCE_CORRECTION_REJECTED, request, session);
        auditService.record(lecturerUsername, requestId, "CORRECTION_REQUEST_REJECTED", "SUCCESS", reason);
        return toRequestView(request);
    }

    /**
     * Centralized atomic ABSENT -> PRESENT correction operation.
     * Re-evaluates the 24-hour deadline AFTER acquiring the pessimistic row lock.
     */
    @Transactional
    public CorrectionAuditViewDto correctAbsentToPresent(
            UUID recordId,
            UUID teacherId,
            String lecturerUsername,
            String rawReason,
            UUID optionalRequestId,
            CorrectionOrigin origin
    ) {
        String reason = rawReason != null ? rawReason.trim() : "";
        if (reason.isEmpty() || reason.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Correction reason is required (max 500 characters)");
        }

        AttendanceRecordEntity record = recordRepository.findByIdForUpdate(recordId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance record not found"));
        AttendanceSessionEntity session = record.getSession();

        if (session.getSessionStatus() != AttendanceSessionStatus.SUBMITTED || session.getOriginalSubmittedAt() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance session is not submitted");
        }
        if (!session.getTeacher().getId().equals(teacherId)) {
            auditService.record(lecturerUsername, recordId, "CORRECTION_DENIED", "FORBIDDEN", "Not session owner");
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the originally responsible lecturer may correct this attendance");
        }
        if (session.getTeacher().getTeacherStatus() != TeacherStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Inactive lecturers cannot perform attendance corrections");
        }
        if (record.getCurrentStatus() != AttendanceStatus.ABSENT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only ABSENT attendance records can be corrected to PRESENT");
        }
        if (auditRepository.existsByAttendanceRecordId(recordId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Attendance record has already been corrected");
        }

        // Re-evaluate authoritative server time AFTER acquiring lock
        Instant now = clock.instant();
        Instant originalSubmittedAt = session.getOriginalSubmittedAt();
        Instant deadline = AttendanceDeadlinePreview.computeLockInstant(originalSubmittedAt);
        if (!now.isBefore(deadline)) {
            requestRepository.findByAttendanceRecordIdAndRequestStatus(recordId, CorrectionRequestStatus.PENDING)
                    .ifPresent(pending -> {
                        pending.expire(now);
                        requestRepository.save(pending);
                    });
            auditService.record(lecturerUsername, recordId, "CORRECTION_DENIED_EXPIRED", "LOCKED", "Deadline passed");
            throw new ResponseStatusException(HttpStatus.CONFLICT, "24-hour correction deadline has passed; attendance is permanently locked");
        }

        record.applyApprovedCorrection();
        recordRepository.save(record);

        AttendanceCorrectionRequestEntity resolvedRequest = null;
        if (optionalRequestId != null) {
            resolvedRequest = requestRepository.findByIdForUpdate(optionalRequestId).orElse(null);
        }
        if (resolvedRequest == null) {
            resolvedRequest = requestRepository
                    .findByAttendanceRecordIdAndRequestStatus(recordId, CorrectionRequestStatus.PENDING)
                    .orElse(null);
        }
        if (resolvedRequest != null && resolvedRequest.getRequestStatus() == CorrectionRequestStatus.PENDING) {
            resolvedRequest.approve(session.getTeacher(), reason, now);
            requestRepository.save(resolvedRequest);
            eventPublisher.publishCorrectionEvent(NotificationEventType.ATTENDANCE_CORRECTION_APPROVED, resolvedRequest, session);
        }

        AttendanceCorrectionAuditEntity audit = auditRepository.save(new AttendanceCorrectionAuditEntity(
                UUID.randomUUID(),
                record,
                session,
                resolvedRequest,
                record.getStudent(),
                session.getTeacher(),
                originalSubmittedAt,
                deadline,
                now,
                reason,
                origin,
                UUID.randomUUID().toString().substring(0, 8)
        ));

        auditService.record(lecturerUsername, audit.getId(), "ATTENDANCE_CORRECTED_TO_PRESENT", "SUCCESS",
                record.getStudent().getUsn().value() + " " + session.getSubject().getCode().value());
        return toAuditView(audit);
    }

    @Scheduled(fixedDelay = 300_000)
    @Transactional
    public int expirePendingRequests() {
        Instant now = clock.instant();
        Instant cutoffSubmittedAt = now.minus(AttendanceDeadlinePreview.CORRECTION_WINDOW);
        return requestRepository.expirePendingOlderThan(cutoffSubmittedAt, now);
    }

    @Transactional(readOnly = true)
    public Page<CorrectionRequestViewDto> getStudentRequests(
            UUID studentId, CorrectionRequestStatus status, UUID subjectId, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by("createdAt").descending());
        return requestRepository.findForStudentFiltered(studentId, status, subjectId, pageable)
                .map(this::toRequestView);
    }

    @Transactional(readOnly = true)
    public CorrectionRequestViewDto getStudentRequest(UUID requestId, UUID studentId) {
        AttendanceCorrectionRequestEntity req = requestRepository.findWithContextById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Correction request not found"));
        if (!req.getStudent().getId().equals(studentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return toRequestView(req);
    }

    @Transactional(readOnly = true)
    public Page<CorrectionRequestViewDto> getTeacherRequests(
            UUID teacherId, CorrectionRequestStatus status, UUID subjectId, UUID sectionId, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by("createdAt").ascending());
        return requestRepository.findForTeacherFiltered(teacherId, status, subjectId, sectionId, pageable)
                .map(this::toRequestView);
    }

    @Transactional(readOnly = true)
    public CorrectionRequestViewDto getTeacherRequest(UUID requestId, UUID teacherId) {
        AttendanceCorrectionRequestEntity req = requestRepository.findWithContextById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Correction request not found"));
        if (!req.getAttendanceRecord().getSession().getTeacher().getId().equals(teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return toRequestView(req);
    }

    @Transactional(readOnly = true)
    public AdminCorrectionOverviewDto getAdminOverview() {
        long pending = requestRepository.countByRequestStatus(CorrectionRequestStatus.PENDING);
        long approved = requestRepository.countByRequestStatus(CorrectionRequestStatus.APPROVED);
        long rejected = requestRepository.countByRequestStatus(CorrectionRequestStatus.REJECTED);
        long expired = requestRepository.countByRequestStatus(CorrectionRequestStatus.EXPIRED);
        long direct = auditRepository.countByCorrectionOrigin(CorrectionOrigin.LECTURER_DIRECT);
        return new AdminCorrectionOverviewDto(pending + approved + rejected + expired, pending, approved, rejected, expired, direct);
    }

    @Transactional(readOnly = true)
    public Page<CorrectionRequestViewDto> searchAdminRequests(
            CorrectionRequestStatus status, UUID departmentId, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by("createdAt").descending());
        return requestRepository.searchAdminRequests(status, departmentId, pageable).map(this::toRequestView);
    }

    @Transactional(readOnly = true)
    public Page<CorrectionAuditViewDto> searchAdminAudit(UUID departmentId, UUID subjectId, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by("correctedAt").descending());
        return auditRepository.searchAdminAudit(departmentId, subjectId, pageable).map(this::toAuditView);
    }

    @Transactional(readOnly = true)
    public byte[] exportAuditCsv() throws IOException {
        List<CorrectionAuditViewDto> rows = auditRepository.findTop200ByOrderByCorrectedAtDesc().stream()
                .map(this::toAuditView).toList();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVPrinter printer = new CSVPrinter(
                new OutputStreamWriter(out, StandardCharsets.UTF_8),
                CSVFormat.DEFAULT.builder()
                        .setHeader("USN", "Student", "ClassDate", "Subject", "Lecturer", "Previous", "New",
                                "OriginalSubmittedAt", "DeadlineAt", "CorrectedAt", "Origin", "Reason")
                        .build())) {
            for (CorrectionAuditViewDto r : rows) {
                printer.printRecord(
                        importService.sanitizeCsvCell(r.usn()),
                        importService.sanitizeCsvCell(r.studentName()),
                        r.classDate(),
                        importService.sanitizeCsvCell(r.subjectCode()),
                        importService.sanitizeCsvCell(r.lecturerName()),
                        r.previousStatus(),
                        r.newStatus(),
                        r.originalSubmittedAt(),
                        r.correctionDeadlineAt(),
                        r.correctedAt(),
                        r.correctionOrigin(),
                        importService.sanitizeCsvCell(r.correctionReason())
                );
            }
        }
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] exportAuditXlsx() throws IOException {
        List<CorrectionAuditViewDto> rows = auditRepository.findTop200ByOrderByCorrectedAtDesc().stream()
                .map(this::toAuditView).toList();
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("CorrectionAudit");
            Row header = sheet.createRow(0);
            String[] cols = {"USN", "Student", "ClassDate", "Subject", "Lecturer", "Previous", "New",
                    "OriginalSubmittedAt", "DeadlineAt", "CorrectedAt", "Origin", "Reason"};
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);
            for (int i = 0; i < rows.size(); i++) {
                CorrectionAuditViewDto r = rows.get(i);
                Row row = sheet.createRow(i + 1);
                row.createCell(0).setCellValue(r.usn());
                row.createCell(1).setCellValue(r.studentName());
                row.createCell(2).setCellValue(r.classDate().toString());
                row.createCell(3).setCellValue(r.subjectCode());
                row.createCell(4).setCellValue(r.lecturerName());
                row.createCell(5).setCellValue(r.previousStatus().name());
                row.createCell(6).setCellValue(r.newStatus().name());
                row.createCell(7).setCellValue(r.originalSubmittedAt().toString());
                row.createCell(8).setCellValue(r.correctionDeadlineAt().toString());
                row.createCell(9).setCellValue(r.correctedAt().toString());
                row.createCell(10).setCellValue(r.correctionOrigin().name());
                row.createCell(11).setCellValue(r.correctionReason());
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private CorrectionRequestViewDto toRequestView(AttendanceCorrectionRequestEntity r) {
        AttendanceRecordEntity ar = r.getAttendanceRecord();
        AttendanceSessionEntity s = ar.getSession();
        Instant now = clock.instant();
        Instant submittedAt = s.getOriginalSubmittedAt();
        Instant deadline = submittedAt != null ? AttendanceDeadlinePreview.computeLockInstant(submittedAt) : null;
        boolean locked = deadline == null || !now.isBefore(deadline);
        CorrectionRequestStatus effectiveStatus =
                (r.getRequestStatus() == CorrectionRequestStatus.PENDING && locked)
                        ? CorrectionRequestStatus.EXPIRED
                        : r.getRequestStatus();

        return new CorrectionRequestViewDto(
                r.getId(),
                ar.getId(),
                s.getId(),
                r.getStudent().getId(),
                r.getStudent().getFirstName() + " " + r.getStudent().getLastName(),
                r.getStudent().getUsn().value(),
                s.getSubject().getCode().value(),
                s.getSubject().getName(),
                s.getDepartment().getCode().value(),
                s.getSemester().getSemesterNumber(),
                s.getSection().getSectionName(),
                s.getClassDate(),
                s.getScheduledStartTime(),
                s.getScheduledEndTime(),
                s.getTeacher().getFirstName() + " " + s.getTeacher().getLastName(),
                s.getTeacher().getFacultyId().value(),
                r.getOriginalStatus(),
                ar.getCurrentStatus(),
                r.getRequestedStatus(),
                r.getStudentExplanation(),
                effectiveStatus,
                submittedAt,
                deadline,
                now,
                locked,
                r.getCreatedAt(),
                r.getReviewedAt(),
                r.getDecisionReason(),
                r.getExpiredAt()
        );
    }

    private CorrectionAuditViewDto toAuditView(AttendanceCorrectionAuditEntity a) {
        AttendanceSessionEntity s = a.getAttendanceSession();
        return new CorrectionAuditViewDto(
                a.getId(),
                a.getAttendanceRecord().getId(),
                s.getId(),
                a.getCorrectionRequest() != null ? a.getCorrectionRequest().getId() : null,
                a.getStudent().getFirstName() + " " + a.getStudent().getLastName(),
                a.getStudent().getUsn().value(),
                s.getSubject().getCode().value(),
                s.getSubject().getName(),
                s.getDepartment().getCode().value(),
                s.getSection().getSectionName(),
                s.getClassDate(),
                a.getTeacher().getFirstName() + " " + a.getTeacher().getLastName(),
                a.getTeacher().getFacultyId().value(),
                a.getPreviousStatus(),
                a.getNewStatus(),
                a.getOriginalSubmittedAt(),
                a.getCorrectionDeadlineAt(),
                a.getCorrectedAt(),
                a.getCorrectionReason(),
                a.getCorrectionOrigin(),
                a.getCorrelationId()
        );
    }
}
