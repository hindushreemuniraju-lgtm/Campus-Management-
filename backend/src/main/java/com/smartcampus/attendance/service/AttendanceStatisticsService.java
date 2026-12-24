package com.smartcampus.attendance.service;

import com.smartcampus.attendance.domain.AttendanceSessionStatus;
import com.smartcampus.attendance.dto.AttendanceDtos.AdminAttendanceOverviewDto;
import com.smartcampus.attendance.dto.AttendanceDtos.AdminStudentAttendanceReportRowDto;
import com.smartcampus.attendance.dto.AttendanceDtos.AttendanceSessionDetailDto;
import com.smartcampus.attendance.dto.AttendanceDtos.AttendanceSessionSummaryDto;
import com.smartcampus.attendance.dto.AttendanceDtos.DepartmentAttendanceSummaryDto;
import com.smartcampus.attendance.dto.AttendanceDtos.StudentAttendanceRecordDto;
import com.smartcampus.attendance.dto.AttendanceDtos.StudentAttendanceSummaryDto;
import com.smartcampus.attendance.dto.AttendanceDtos.SubjectAttendanceDto;
import com.smartcampus.attendance.persistence.entity.AttendanceRecordEntity;
import com.smartcampus.attendance.persistence.entity.AttendanceSessionEntity;
import com.smartcampus.attendance.persistence.repository.AttendanceRecordJpaRepository;
import com.smartcampus.attendance.persistence.repository.AttendanceSessionJpaRepository;
import com.smartcampus.common.domain.AttendanceStatus;
import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.common.util.AttendanceCalculator;
import com.smartcampus.common.util.AttendanceCalculator.AttendancePolicyBand;
import com.smartcampus.timetable.service.TimetableImportService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Computes student, subject, department, and administrator attendance analytics
 * strictly from SUBMITTED attendance sessions.
 */
@Service
public class AttendanceStatisticsService {

    private final AttendanceSessionJpaRepository sessionRepository;
    private final AttendanceRecordJpaRepository recordRepository;
    private final AttendanceSessionService sessionService;
    private final TimetableImportService importService;
    private final BigDecimal minimumThreshold;

    public AttendanceStatisticsService(
            AttendanceSessionJpaRepository sessionRepository,
            AttendanceRecordJpaRepository recordRepository,
            AttendanceSessionService sessionService,
            TimetableImportService importService,
            @Value("${smartcampus.attendance.minimum-percentage:85}") BigDecimal minimumThreshold
    ) {
        this.sessionRepository = sessionRepository;
        this.recordRepository = recordRepository;
        this.sessionService = sessionService;
        this.importService = importService;
        this.minimumThreshold = minimumThreshold;
    }

    @Transactional(readOnly = true)
    public StudentAttendanceSummaryDto getStudentSummary(UUID studentId, UUID academicYearId, UUID semesterId) {
        List<Object[]> overallRows = recordRepository.aggregateOverallForStudent(studentId);
        long total = 0;
        long present = 0;
        if (!overallRows.isEmpty() && overallRows.get(0)[0] != null) {
            total = ((Number) overallRows.get(0)[0]).longValue();
            present = overallRows.get(0)[1] != null ? ((Number) overallRows.get(0)[1]).longValue() : 0L;
        }
        long absent = Math.max(0, total - present);
        boolean hasAttendance = total > 0;
        BigDecimal overallPct = hasAttendance
                ? AttendanceCalculator.calculatePercentage((int) present, (int) total, 0)
                : BigDecimal.ZERO;
        boolean overallBelowThreshold = hasAttendance
                && !AttendanceCalculator.meetsMinimumThresholdExact(present, total, minimumThreshold);

        List<SubjectAttendanceDto> subjects = getStudentSubjects(studentId, academicYearId, semesterId);
        long shortageSubjectsCount = subjects.stream().filter(SubjectAttendanceDto::belowThreshold).count();
        boolean hasSubjectShortage = shortageSubjectsCount > 0;

        AttendancePolicyBand band = hasAttendance
                ? (hasSubjectShortage
                        ? AttendancePolicyBand.ATTENDANCE_SHORTAGE
                        : AttendanceCalculator.classifyBandExact(present, total, minimumThreshold))
                : AttendancePolicyBand.NO_ATTENDANCE_RECORDED;
        boolean belowThreshold = overallBelowThreshold || hasSubjectShortage;
        Long additionalNeeded = AttendanceCalculator.calculateAdditionalClassesNeeded(present, total, minimumThreshold);
        Long skippable = AttendanceCalculator.calculateSkippableClasses(present, total, minimumThreshold);

        List<StudentAttendanceRecordDto> recent = getStudentHistory(studentId, null, null, null, null, 0, 10).getContent();

        return new StudentAttendanceSummaryDto(
                hasAttendance,
                total,
                present,
                absent,
                overallPct,
                minimumThreshold,
                belowThreshold,
                hasSubjectShortage,
                shortageSubjectsCount,
                band.name(),
                band.label(),
                additionalNeeded,
                skippable,
                subjects,
                recent);
    }

    @Transactional(readOnly = true)
    public List<SubjectAttendanceDto> getStudentSubjects(UUID studentId, UUID academicYearId, UUID semesterId) {
        return recordRepository.aggregateBySubjectForStudent(studentId, academicYearId, semesterId).stream()
                .map(row -> {
                    UUID subId = (UUID) row[0];
                    String code = ((SubjectCode) row[1]).value();
                    String name = (String) row[2];
                    long total = ((Number) row[3]).longValue();
                    long present = row[4] != null ? ((Number) row[4]).longValue() : 0L;
                    long absent = Math.max(0, total - present);
                    BigDecimal pct = AttendanceCalculator.calculatePercentage((int) present, (int) total, 0);
                    boolean below = total > 0
                            && !AttendanceCalculator.meetsMinimumThresholdExact(present, total, minimumThreshold);
                    AttendancePolicyBand band = AttendanceCalculator.classifyBandExact(present, total, minimumThreshold);
                    Long additionalNeeded = AttendanceCalculator.calculateAdditionalClassesNeeded(present, total, minimumThreshold);
                    Long skippable = AttendanceCalculator.calculateSkippableClasses(present, total, minimumThreshold);
                    return new SubjectAttendanceDto(
                            subId, code, name, total, present, absent, pct, below,
                            band.name(), band.label(), additionalNeeded, skippable);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<StudentAttendanceRecordDto> getStudentHistory(
            UUID studentId,
            UUID subjectId,
            AttendanceStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size
    ) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by("session.classDate").descending().and(Sort.by("session.scheduledStartTime").descending())
        );
        return recordRepository.findStudentSubmittedHistory(studentId, subjectId, status, fromDate, toDate, pageable)
                .map(this::toStudentRecordDto);
    }

    @Transactional(readOnly = true)
    public AdminAttendanceOverviewDto getAdminOverview(LocalDate fromDate, LocalDate toDate) {
        long submittedSessions = sessionRepository.countBySessionStatus(AttendanceSessionStatus.SUBMITTED);
        long draftSessions = sessionRepository.countBySessionStatus(AttendanceSessionStatus.DRAFT);

        List<DepartmentAttendanceSummaryDto> byDept = recordRepository.aggregateByDepartment(fromDate, toDate).stream()
                .map(row -> {
                    String deptCode = ((DepartmentCode) row[0]).value();
                    long total = ((Number) row[1]).longValue();
                    long present = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                    BigDecimal pct = AttendanceCalculator.calculatePercentage((int) present, (int) total, 0);
                    return new DepartmentAttendanceSummaryDto(deptCode, total, present, pct);
                })
                .toList();

        List<AdminStudentAttendanceReportRowDto> studentRows = getAdminStudentReport(null, null, fromDate, toDate);
        long totalMarks = studentRows.stream().mapToLong(AdminStudentAttendanceReportRowDto::totalSessions).sum();
        long lowCount = studentRows.stream().filter(AdminStudentAttendanceReportRowDto::belowThreshold).count();

        return new AdminAttendanceOverviewDto(submittedSessions, draftSessions, totalMarks, lowCount, minimumThreshold, byDept);
    }

    @Transactional(readOnly = true)
    public Page<AttendanceSessionSummaryDto> searchAdminSessions(
            UUID academicYearId, UUID departmentId, UUID semesterId, UUID sectionId,
            UUID subjectId, UUID teacherId, AttendanceSessionStatus status,
            LocalDate fromDate, LocalDate toDate, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by("classDate").descending().and(Sort.by("scheduledStartTime").descending())
        );
        return sessionRepository.searchAdminSessions(
                academicYearId, departmentId, semesterId, sectionId, subjectId, teacherId, status, fromDate, toDate, pageable)
                .map(sessionService::toSummary);
    }

    @Transactional(readOnly = true)
    public AttendanceSessionDetailDto getAdminSessionDetail(UUID sessionId) {
        AttendanceSessionEntity session = sessionRepository.findWithContextById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attendance session not found"));
        return sessionService.buildDetail(session);
    }

    @Transactional(readOnly = true)
    public List<AdminStudentAttendanceReportRowDto> getAdminStudentReport(
            UUID departmentId, UUID sectionId, LocalDate fromDate, LocalDate toDate
    ) {
        Map<UUID, Long> shortageSubjectsByStudent = new HashMap<>();
        for (Object[] row : recordRepository.aggregateStudentSubjectsForAdminReport(departmentId, sectionId, fromDate, toDate)) {
            UUID stId = (UUID) row[0];
            long subTotal = ((Number) row[2]).longValue();
            long subPresent = row[3] != null ? ((Number) row[3]).longValue() : 0L;
            if (subTotal > 0 && !AttendanceCalculator.meetsMinimumThresholdExact(subPresent, subTotal, minimumThreshold)) {
                shortageSubjectsByStudent.merge(stId, 1L, Long::sum);
            }
        }

        return recordRepository.aggregateStudentsForAdminReport(departmentId, sectionId, fromDate, toDate).stream()
                .map(row -> {
                    UUID stId = (UUID) row[0];
                    String usn = ((StudentUsn) row[1]).value();
                    String name = row[2] + " " + row[3];
                    long total = ((Number) row[4]).longValue();
                    long present = row[5] != null ? ((Number) row[5]).longValue() : 0L;
                    long absent = Math.max(0, total - present);
                    BigDecimal pct = AttendanceCalculator.calculatePercentage((int) present, (int) total, 0);
                    long shortageSubjectsCount = shortageSubjectsByStudent.getOrDefault(stId, 0L);
                    boolean hasSubjectShortage = shortageSubjectsCount > 0;
                    boolean overallBelow = total > 0
                            && !AttendanceCalculator.meetsMinimumThresholdExact(present, total, minimumThreshold);
                    boolean below = overallBelow || hasSubjectShortage;
                    AttendancePolicyBand band = total == 0
                            ? AttendancePolicyBand.NO_ATTENDANCE_RECORDED
                            : (hasSubjectShortage
                                    ? AttendancePolicyBand.ATTENDANCE_SHORTAGE
                                    : AttendanceCalculator.classifyBandExact(present, total, minimumThreshold));
                    return new AdminStudentAttendanceReportRowDto(
                            stId, usn, name, total, present, absent, pct, below,
                            hasSubjectShortage, shortageSubjectsCount, band.name(), band.label());
                })
                .toList();
    }

    public byte[] exportAdminReportCsv(List<AdminStudentAttendanceReportRowDto> rows) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVPrinter printer = new CSVPrinter(
                new OutputStreamWriter(out, StandardCharsets.UTF_8),
                CSVFormat.DEFAULT.builder()
                        .setHeader("USN", "StudentName", "TotalSessions", "Present", "Absent", "Percentage", "Status", "ShortageSubjects", "BelowThreshold")
                        .build())) {
            for (AdminStudentAttendanceReportRowDto r : rows) {
                printer.printRecord(
                        importService.sanitizeCsvCell(r.usn()),
                        importService.sanitizeCsvCell(r.studentName()),
                        r.totalSessions(),
                        r.presentSessions(),
                        r.absentSessions(),
                        r.percentage(),
                        importService.sanitizeCsvCell(r.statusLabel()),
                        r.shortageSubjectsCount(),
                        r.belowThreshold() ? "YES" : "NO"
                );
            }
        }
        return out.toByteArray();
    }

    public byte[] exportAdminReportXlsx(List<AdminStudentAttendanceReportRowDto> rows) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("AttendanceReport");
            Row header = sheet.createRow(0);
            String[] cols = {"USN", "StudentName", "TotalSessions", "Present", "Absent", "Percentage", "Status", "ShortageSubjects", "BelowThreshold"};
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);
            for (int i = 0; i < rows.size(); i++) {
                AdminStudentAttendanceReportRowDto r = rows.get(i);
                Row row = sheet.createRow(i + 1);
                row.createCell(0).setCellValue(r.usn());
                row.createCell(1).setCellValue(r.studentName());
                row.createCell(2).setCellValue(r.totalSessions());
                row.createCell(3).setCellValue(r.presentSessions());
                row.createCell(4).setCellValue(r.absentSessions());
                row.createCell(5).setCellValue(r.percentage().doubleValue());
                row.createCell(6).setCellValue(r.statusLabel());
                row.createCell(7).setCellValue(r.shortageSubjectsCount());
                row.createCell(8).setCellValue(r.belowThreshold() ? "YES" : "NO");
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private StudentAttendanceRecordDto toStudentRecordDto(AttendanceRecordEntity r) {
        AttendanceSessionEntity s = r.getSession();
        return new StudentAttendanceRecordDto(
                r.getId(),
                s.getId(),
                s.getClassDate(),
                s.getScheduledStartTime(),
                s.getScheduledEndTime(),
                s.getSubject().getCode().value(),
                s.getSubject().getName(),
                s.getTeacher().getFirstName() + " " + s.getTeacher().getLastName(),
                s.getDepartment().getCode().value(),
                s.getSemester().getSemesterNumber(),
                s.getSection().getSectionName(),
                r.getCurrentStatus(),
                s.getOriginalSubmittedAt()
        );
    }
}
