package com.smartcampus.examination.service;

import com.smartcampus.common.util.MarksCalculator;
import com.smartcampus.examination.domain.AssessmentStatus;
import com.smartcampus.examination.domain.MarkResultStatus;
import com.smartcampus.examination.domain.PolicyStatus;
import com.smartcampus.examination.dto.ExaminationDtos.AdminMarksOverviewDto;
import com.smartcampus.examination.dto.ExaminationDtos.AdminStudentMarksReportRowDto;
import com.smartcampus.examination.dto.ExaminationDtos.AssessmentSummaryDto;
import com.smartcampus.examination.dto.ExaminationDtos.DepartmentMarksSummaryDto;
import com.smartcampus.examination.dto.ExaminationDtos.PolicyCalculationPreviewDto;
import com.smartcampus.examination.dto.ExaminationDtos.StudentMarksSummaryDto;
import com.smartcampus.examination.dto.ExaminationDtos.StudentPublishedAssessmentDto;
import com.smartcampus.examination.dto.ExaminationDtos.StudentSubjectMarksSummaryDto;
import com.smartcampus.examination.persistence.entity.AssessmentComponentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentEntity;
import com.smartcampus.examination.persistence.entity.AssessmentMarkEntity;
import com.smartcampus.examination.persistence.entity.AssessmentPolicyEntity;
import com.smartcampus.examination.persistence.repository.AssessmentComponentJpaRepository;
import com.smartcampus.examination.persistence.repository.AssessmentJpaRepository;
import com.smartcampus.examination.persistence.repository.AssessmentMarkJpaRepository;
import com.smartcampus.examination.persistence.repository.AssessmentPolicyJpaRepository;
import com.smartcampus.examination.persistence.repository.MarksAmendmentAuditJpaRepository;
import com.smartcampus.examination.service.MarksCalculationService.ComponentScoreInput;
import com.smartcampus.timetable.service.TimetableImportService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AcademicPerformanceService {

    private final AssessmentMarkJpaRepository markRepository;
    private final AssessmentJpaRepository assessmentRepository;
    private final AssessmentPolicyJpaRepository policyRepository;
    private final AssessmentComponentJpaRepository componentRepository;
    private final MarksAmendmentAuditJpaRepository auditRepository;
    private final MarksCalculationService calculationService;
    private final AssessmentManagementService assessmentService;
    private final TimetableImportService timetableImportService;

    public AcademicPerformanceService(
            AssessmentMarkJpaRepository markRepository,
            AssessmentJpaRepository assessmentRepository,
            AssessmentPolicyJpaRepository policyRepository,
            AssessmentComponentJpaRepository componentRepository,
            MarksAmendmentAuditJpaRepository auditRepository,
            MarksCalculationService calculationService,
            AssessmentManagementService assessmentService,
            TimetableImportService timetableImportService
    ) {
        this.markRepository = markRepository;
        this.assessmentRepository = assessmentRepository;
        this.policyRepository = policyRepository;
        this.componentRepository = componentRepository;
        this.auditRepository = auditRepository;
        this.calculationService = calculationService;
        this.assessmentService = assessmentService;
        this.timetableImportService = timetableImportService;
    }

    @Transactional(readOnly = true)
    public StudentMarksSummaryDto getStudentSummary(UUID studentId, UUID academicYearId, UUID semesterId) {
        List<AssessmentMarkEntity> allPublished = markRepository.findAllPublishedForStudent(studentId, academicYearId, semesterId);
        boolean hasMarks = !allPublished.isEmpty();

        long scoredCount = 0;
        long absentCount = 0;
        BigDecimal pctSum = BigDecimal.ZERO;
        List<StudentPublishedAssessmentDto> allDtos = new ArrayList<>();

        for (AssessmentMarkEntity m : allPublished) {
            StudentPublishedAssessmentDto dto = toStudentDto(m);
            allDtos.add(dto);
            if (m.getResultStatus() == MarkResultStatus.SCORED && dto.percentage() != null) {
                scoredCount++;
                pctSum = pctSum.add(dto.percentage());
            } else if (m.getResultStatus() == MarkResultStatus.ABSENT) {
                absentCount++;
            }
        }

        BigDecimal overallAvgPct = scoredCount > 0
                ? pctSum.divide(BigDecimal.valueOf(scoredCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        List<StudentSubjectMarksSummaryDto> subjects = buildSubjectSummaries(allPublished);
        List<StudentPublishedAssessmentDto> recent = allDtos.stream()
                .sorted((a, b) -> b.assessmentDate().compareTo(a.assessmentDate()))
                .limit(10)
                .toList();

        return new StudentMarksSummaryDto(
                hasMarks, allPublished.size(), scoredCount, absentCount, overallAvgPct, subjects, recent);
    }

    @Transactional(readOnly = true)
    public List<StudentSubjectMarksSummaryDto> getStudentSubjects(UUID studentId, UUID academicYearId, UUID semesterId) {
        List<AssessmentMarkEntity> allPublished = markRepository.findAllPublishedForStudent(studentId, academicYearId, semesterId);
        return buildSubjectSummaries(allPublished);
    }

    @Transactional(readOnly = true)
    public Page<StudentPublishedAssessmentDto> getStudentHistory(
            UUID studentId, UUID academicYearId, UUID semesterId, UUID subjectId,
            LocalDate fromDate, LocalDate toDate, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by("assessment.assessmentDate").descending());
        return markRepository.findPublishedForStudent(
                studentId, academicYearId, semesterId, subjectId, fromDate, toDate, pageable)
                .map(this::toStudentDto);
    }

    @Transactional(readOnly = true)
    public StudentPublishedAssessmentDto getStudentAssessmentMark(UUID studentId, UUID assessmentId) {
        List<AssessmentMarkEntity> marks = markRepository.findAllPublishedForStudent(studentId, null, null);
        return marks.stream()
                .filter(m -> m.getAssessment().getId().equals(assessmentId))
                .findFirst()
                .map(this::toStudentDto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Published assessment mark not found"));
    }

    @Transactional(readOnly = true)
    public AdminMarksOverviewDto getAdminOverview() {
        long drafts = assessmentRepository.countByAssessmentStatus(AssessmentStatus.DRAFT);
        long published = assessmentRepository.countByAssessmentStatus(AssessmentStatus.PUBLISHED);
        long activePolicies = policyRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(p -> p.getPolicyStatus() == PolicyStatus.ACTIVE)
                .count();
        long totalAmendments = auditRepository.count();

        List<DepartmentMarksSummaryDto> byDept = markRepository.aggregateDepartmentPerformance().stream()
                .map(row -> {
                    String deptCode = row[0].toString();
                    long total = ((Number) row[1]).longValue();
                    long scored = row[2] != null ? ((Number) row[2]).longValue() : 0L;
                    long absent = row[3] != null ? ((Number) row[3]).longValue() : 0L;
                    BigDecimal avgPct = row[4] != null
                            ? BigDecimal.valueOf(((Number) row[4]).doubleValue()).setScale(2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    return new DepartmentMarksSummaryDto(deptCode, total, scored, absent, avgPct);
                })
                .toList();

        long totalPublishedMarks = byDept.stream().mapToLong(DepartmentMarksSummaryDto::totalMarks).sum();
        return new AdminMarksOverviewDto(drafts, published, activePolicies, totalPublishedMarks, totalAmendments, byDept);
    }

    @Transactional(readOnly = true)
    public Page<AssessmentSummaryDto> searchAdminAssessments(
            UUID departmentId, UUID semesterId, UUID subjectId, AssessmentStatus status, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 100),
                Sort.by("assessmentDate").descending());
        return assessmentRepository.searchAdminAssessments(departmentId, semesterId, subjectId, status, pageable)
                .map(assessmentService::toSummary);
    }

    @Transactional(readOnly = true)
    public List<AdminStudentMarksReportRowDto> getAdminStudentReport(UUID departmentId, UUID semesterId, UUID subjectId) {
        return markRepository.aggregateAdminStudentReport(departmentId, semesterId, subjectId).stream()
                .map(row -> {
                    UUID stId = (UUID) row[0];
                    String usn = row[1].toString();
                    String name = row[2] + " " + row[3];
                    long total = ((Number) row[4]).longValue();
                    long scored = row[5] != null ? ((Number) row[5]).longValue() : 0L;
                    long absent = row[6] != null ? ((Number) row[6]).longValue() : 0L;
                    BigDecimal avgPct = row[7] != null
                            ? BigDecimal.valueOf(((Number) row[7]).doubleValue()).setScale(2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    return new AdminStudentMarksReportRowDto(stId, usn, name, total, scored, absent, avgPct);
                })
                .toList();
    }

    public byte[] exportAdminMarksCsv(List<AdminStudentMarksReportRowDto> rows) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVPrinter printer = new CSVPrinter(
                new OutputStreamWriter(out, StandardCharsets.UTF_8),
                CSVFormat.DEFAULT.builder()
                        .setHeader("USN", "StudentName", "PublishedAssessments", "Scored", "Absent", "AveragePercentage")
                        .build())) {
            for (AdminStudentMarksReportRowDto r : rows) {
                printer.printRecord(
                        timetableImportService.sanitizeCsvCell(r.usn()),
                        timetableImportService.sanitizeCsvCell(r.studentName()),
                        r.totalAssessments(),
                        r.scoredAssessments(),
                        r.absentAssessments(),
                        r.averagePercentage()
                );
            }
        }
        return out.toByteArray();
    }

    public byte[] exportAdminMarksXlsx(List<AdminStudentMarksReportRowDto> rows) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("MarksReport");
            Row header = sheet.createRow(0);
            String[] cols = {"USN", "StudentName", "PublishedAssessments", "Scored", "Absent", "AveragePercentage"};
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);
            for (int i = 0; i < rows.size(); i++) {
                AdminStudentMarksReportRowDto r = rows.get(i);
                Row row = sheet.createRow(i + 1);
                row.createCell(0).setCellValue(r.usn());
                row.createCell(1).setCellValue(r.studentName());
                row.createCell(2).setCellValue(r.totalAssessments());
                row.createCell(3).setCellValue(r.scoredAssessments());
                row.createCell(4).setCellValue(r.absentAssessments());
                row.createCell(5).setCellValue(r.averagePercentage().doubleValue());
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private List<StudentSubjectMarksSummaryDto> buildSubjectSummaries(List<AssessmentMarkEntity> marks) {
        Map<UUID, List<AssessmentMarkEntity>> grouped = new LinkedHashMap<>();
        for (AssessmentMarkEntity m : marks) {
            grouped.computeIfAbsent(m.getAssessment().getSubject().getId(), k -> new ArrayList<>()).add(m);
        }

        List<StudentSubjectMarksSummaryDto> out = new ArrayList<>();
        for (List<AssessmentMarkEntity> subMarks : grouped.values()) {
            AssessmentEntity first = subMarks.get(0).getAssessment();
            AssessmentPolicyEntity policy = subMarks.stream()
                    .map(m -> m.getAssessment().getPolicy())
                    .filter(p -> p != null)
                    .findFirst()
                    .orElse(null);

            List<StudentPublishedAssessmentDto> assessmentDtos = subMarks.stream().map(this::toStudentDto).toList();
            if (policy == null) {
                out.add(new StudentSubjectMarksSummaryDto(
                        first.getSubject().getId(),
                        first.getSubject().getCode().value(),
                        first.getSubject().getName(),
                        first.getSubject().getSubjectType(),
                        false,
                        null,
                        null,
                        null,
                        false,
                        true,
                        null,
                        null,
                        "Assessment Policy Not Configured",
                        assessmentDtos
                ));
                continue;
            }

            List<AssessmentComponentEntity> comps = componentRepository.findByPolicyIdOrderByDisplayOrderAsc(policy.getId());
            Map<String, ComponentScoreInput> inputs = new HashMap<>();
            for (AssessmentMarkEntity m : subMarks) {
                if (m.getAssessment().getComponent() != null) {
                    String code = m.getAssessment().getComponent().getComponentCode();
                    inputs.put(code, new ComponentScoreInput(
                            m.getAssessment().getComponent().getId(),
                            code,
                            m.getResultStatus(),
                            m.getRawMarks()
                    ));
                }
            }
            PolicyCalculationPreviewDto calc = calculationService.calculateForPolicy(policy, comps, inputs);
            out.add(new StudentSubjectMarksSummaryDto(
                    first.getSubject().getId(),
                    first.getSubject().getCode().value(),
                    first.getSubject().getName(),
                    first.getSubject().getSubjectType(),
                    true,
                    policy.getPolicyName(),
                    policy.getSchemeCode(),
                    policy.getCalculationStrategy(),
                    calc.policyComplete(),
                    !calc.policyComplete(),
                    calc.calculatedInternalMarks(),
                    calc.maxInternalMarks(),
                    calc.explanation(),
                    assessmentDtos
            ));
        }
        return out;
    }

    private StudentPublishedAssessmentDto toStudentDto(AssessmentMarkEntity m) {
        AssessmentEntity a = m.getAssessment();
        BigDecimal pct = m.getResultStatus() == MarkResultStatus.SCORED
                ? MarksCalculator.calculatePercentage(m.getRawMarks(), a.getMaxMarks(), false)
                : (m.getResultStatus() == MarkResultStatus.ABSENT ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : null);
        boolean amended = m.getOriginalPublishedStatus() != null
                && (m.getOriginalPublishedStatus() != m.getResultStatus()
                || (m.getOriginalPublishedMarks() == null ? m.getRawMarks() != null
                : m.getRawMarks() == null || m.getOriginalPublishedMarks().compareTo(m.getRawMarks()) != 0));
        return new StudentPublishedAssessmentDto(
                m.getId(),
                a.getId(),
                a.getSubject().getCode().value(),
                a.getSubject().getName(),
                a.getComponent() != null ? a.getComponent().getComponentCode() : null,
                a.getComponent() != null ? a.getComponent().getComponentName() : null,
                a.getAssessmentTitle(),
                a.getAssessmentDate(),
                a.getMaxMarks(),
                m.getResultStatus(),
                m.getRawMarks(),
                pct,
                m.getRemarks(),
                a.getPublishedAt(),
                amended,
                m.getOriginalPublishedMarks(),
                m.getOriginalPublishedStatus()
        );
    }
}
