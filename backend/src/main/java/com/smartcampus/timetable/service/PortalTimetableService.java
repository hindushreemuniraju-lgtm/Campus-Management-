package com.smartcampus.timetable.service;

import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import com.smartcampus.student.persistence.repository.StudentEnrollmentJpaRepository;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.dto.TimetableDtos.PeriodDto;
import com.smartcampus.timetable.dto.TimetableDtos.ScheduleSlotDto;
import com.smartcampus.timetable.dto.TimetableDtos.StudentTimetableResponse;
import com.smartcampus.timetable.dto.TimetableDtos.TeacherTimetableResponse;
import com.smartcampus.timetable.persistence.entity.TimetableDateOverrideEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableDateOverrideJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryFacultyJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableVersionJpaRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds role-scoped teacher and student schedules with campus timezone
 * current/upcoming class indicators and formula-safe exports.
 */
@Service
public class PortalTimetableService {

    private final TimetableEntryJpaRepository entryRepository;
    private final TimetableEntryFacultyJpaRepository entryFacultyRepository;
    private final TimetableVersionJpaRepository versionRepository;
    private final PeriodConfigurationJpaRepository periodRepository;
    private final StudentEnrollmentJpaRepository enrollmentRepository;
    private final TimetableImportService importService;
    private final TimetableDateOverrideJpaRepository overrideRepository;
    private final Clock clock;
    private final ZoneId campusZone;

    public PortalTimetableService(
            TimetableEntryJpaRepository entryRepository,
            TimetableEntryFacultyJpaRepository entryFacultyRepository,
            TimetableVersionJpaRepository versionRepository,
            PeriodConfigurationJpaRepository periodRepository,
            StudentEnrollmentJpaRepository enrollmentRepository,
            TimetableImportService importService,
            TimetableDateOverrideJpaRepository overrideRepository,
            Clock clock,
            @Value("${smartcampus.campus.timezone:Asia/Kolkata}") String timezone
    ) {
        this.entryRepository = entryRepository;
        this.entryFacultyRepository = entryFacultyRepository;
        this.versionRepository = versionRepository;
        this.periodRepository = periodRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.importService = importService;
        this.overrideRepository = overrideRepository;
        this.clock = clock;
        this.campusZone = ZoneId.of(timezone);
    }

    @Transactional(readOnly = true)
    public TeacherTimetableResponse getTeacherSchedule(UUID teacherId, LocalDate requestedWeekDate) {
        ZonedDateTime nowZoned = ZonedDateTime.now(clock).withZoneSameInstant(campusZone);
        LocalDate today = nowZoned.toLocalDate();
        LocalTime nowTime = nowZoned.toLocalTime();
        LocalDate anchor = requestedWeekDate != null ? requestedWeekDate : today;
        LocalDate weekStart = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(5);

        List<TimetableEntryEntity> entries = entryRepository.findPublishedForTeacherInDateRange(teacherId, weekStart, weekEnd);
        List<TimetableDateOverrideEntity> weekOverrides = overrideRepository.findActiveInDateRange(weekStart, weekEnd);
        java.util.Map<String, TimetableDateOverrideEntity> overrideMap = new java.util.HashMap<>();
        for (TimetableDateOverrideEntity ov : weekOverrides) {
            overrideMap.put(ov.getOriginalEntry().getId() + ":" + ov.getOverrideDate(), ov);
        }

        java.util.List<ScheduleSlotDto> mutableSlots = new java.util.ArrayList<>();
        java.util.Set<UUID> seenOverrideIds = new java.util.HashSet<>();
        for (TimetableEntryEntity e : entries) {
            if (!isActiveOnWeekDay(e.getTimetableVersion(), weekStart, e.getDayOfWeek())) continue;
            LocalDate slotDate = weekStart.with(TemporalAdjusters.nextOrSame(e.getDayOfWeek()));
            TimetableDateOverrideEntity ov = overrideMap.get(e.getId() + ":" + slotDate);
            if (ov != null) {
                seenOverrideIds.add(ov.getId());
                mutableSlots.add(toAdjustedSlot(e, ov, today, nowTime));
            } else {
                mutableSlots.add(toSlot(e, today, nowTime));
            }
        }
        // Include incoming substituted/exchanged classes where this teacher is covering
        for (TimetableDateOverrideEntity ov : weekOverrides) {
            if (!seenOverrideIds.contains(ov.getId()) && ov.getEffectiveTeacher().getId().equals(teacherId)) {
                mutableSlots.add(toAdjustedSlot(ov.getOriginalEntry(), ov, today, nowTime));
            }
        }

        List<ScheduleSlotDto> slots = mutableSlots.stream()
                .sorted(Comparator.comparing(ScheduleSlotDto::dayOfWeek).thenComparing(ScheduleSlotDto::startTime))
                .toList();

        double weeklyHours = slots.stream()
                .mapToDouble(s -> Duration.between(s.startTime(), s.endTime()).toMinutes() / 60.0)
                .sum();

        ScheduleSlotDto current = slots.stream().filter(ScheduleSlotDto::currentClass).findFirst().orElse(null);
        ScheduleSlotDto next = slots.stream().filter(ScheduleSlotDto::upcomingClass).findFirst().orElse(null);

        return new TeacherTimetableResponse(weekStart, weekEnd, today, Math.round(weeklyHours * 100.0) / 100.0,
                current, next, slots, loadActivePeriods());
    }

    @Transactional(readOnly = true)
    public StudentTimetableResponse getStudentSchedule(UUID studentId, LocalDate requestedWeekDate) {
        ZonedDateTime nowZoned = ZonedDateTime.now(clock).withZoneSameInstant(campusZone);
        LocalDate today = nowZoned.toLocalDate();
        LocalTime nowTime = nowZoned.toLocalTime();
        LocalDate anchor = requestedWeekDate != null ? requestedWeekDate : today;
        LocalDate weekStart = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(5);

        StudentEnrollmentEntity enrollment = enrollmentRepository.findByStudentIdAndActiveTrue(studentId).orElse(null);
        if (enrollment == null) {
            return new StudentTimetableResponse(false, null, null, 0, null, null, null,
                    weekStart, weekEnd, today, null, null, List.of(), loadActivePeriods());
        }

        List<TimetableVersionEntity> publishedVersions = versionRepository
                .findActivePublishedForSectionOnDate(enrollment.getSection().getId(), anchor);

        if (publishedVersions.isEmpty()) {
            return new StudentTimetableResponse(
                    false,
                    enrollment.getDepartment().getCode().value(),
                    enrollment.getAcademicYear().getYearLabel(),
                    enrollment.getSemester().getSemesterNumber(),
                    enrollment.getSection().getSectionName(),
                    null, null, weekStart, weekEnd, today, null, null, List.of(), loadActivePeriods());
        }

        TimetableVersionEntity activeVersion = publishedVersions.get(0);
        List<TimetableEntryEntity> entries = entryRepository
                .findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(activeVersion.getId());
        List<TimetableDateOverrideEntity> weekOverrides = overrideRepository.findActiveInDateRange(weekStart, weekEnd);
        java.util.Map<String, TimetableDateOverrideEntity> overrideMap = new java.util.HashMap<>();
        for (TimetableDateOverrideEntity ov : weekOverrides) {
            overrideMap.put(ov.getOriginalEntry().getId() + ":" + ov.getOverrideDate(), ov);
        }

        List<ScheduleSlotDto> slots = entries.stream()
                .map(e -> {
                    LocalDate slotDate = weekStart.with(TemporalAdjusters.nextOrSame(e.getDayOfWeek()));
                    TimetableDateOverrideEntity ov = overrideMap.get(e.getId() + ":" + slotDate);
                    return ov != null ? toAdjustedSlot(e, ov, today, nowTime) : toSlot(e, today, nowTime);
                })
                .sorted(Comparator.comparing(ScheduleSlotDto::dayOfWeek).thenComparing(ScheduleSlotDto::startTime))
                .toList();

        ScheduleSlotDto current = slots.stream().filter(ScheduleSlotDto::currentClass).findFirst().orElse(null);
        ScheduleSlotDto next = slots.stream().filter(ScheduleSlotDto::upcomingClass).findFirst().orElse(null);

        return new StudentTimetableResponse(
                true,
                enrollment.getDepartment().getCode().value(),
                enrollment.getAcademicYear().getYearLabel(),
                enrollment.getSemester().getSemesterNumber(),
                enrollment.getSection().getSectionName(),
                activeVersion.getEffectiveFrom(),
                activeVersion.getEffectiveTo(),
                weekStart,
                weekEnd,
                today,
                current,
                next,
                slots,
                loadActivePeriods()
        );
    }

    public byte[] exportSlotsCsv(String title, List<ScheduleSlotDto> slots) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVPrinter printer = new CSVPrinter(
                new OutputStreamWriter(out, StandardCharsets.UTF_8),
                CSVFormat.DEFAULT.builder()
                        .setHeader("Context", "Day", "Period", "Start", "End", "SubjectCode", "SubjectName",
                                "ClassType", "Classroom", "Lecturer", "Department", "Semester", "Section")
                        .build())) {
            for (ScheduleSlotDto s : slots) {
                printer.printRecord(
                        importService.sanitizeCsvCell(title),
                        s.dayOfWeek().name(),
                        s.periodNumber(),
                        s.startTime().toString(),
                        s.endTime().toString(),
                        importService.sanitizeCsvCell(s.subjectCode()),
                        importService.sanitizeCsvCell(s.subjectName()),
                        s.classType().name(),
                        importService.sanitizeCsvCell(s.classroomCode()),
                        importService.sanitizeCsvCell(s.lecturerName()),
                        importService.sanitizeCsvCell(s.departmentCode()),
                        s.semesterNumber(),
                        importService.sanitizeCsvCell(s.sectionName())
                );
            }
        }
        return out.toByteArray();
    }

    public byte[] exportSlotsXlsx(String title, List<ScheduleSlotDto> slots) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Timetable");
            Row header = sheet.createRow(0);
            String[] cols = {"Context", "Day", "Period", "Start", "End", "SubjectCode", "SubjectName",
                    "ClassType", "Classroom", "Lecturer", "Department", "Semester", "Section"};
            for (int i = 0; i < cols.length; i++) {
                header.createCell(i).setCellValue(cols[i]);
            }
            for (int r = 0; r < slots.size(); r++) {
                ScheduleSlotDto s = slots.get(r);
                Row row = sheet.createRow(r + 1);
                row.createCell(0).setCellValue(title);
                row.createCell(1).setCellValue(s.dayOfWeek().name());
                row.createCell(2).setCellValue(s.periodNumber());
                row.createCell(3).setCellValue(s.startTime().toString());
                row.createCell(4).setCellValue(s.endTime().toString());
                row.createCell(5).setCellValue(s.subjectCode());
                row.createCell(6).setCellValue(s.subjectName());
                row.createCell(7).setCellValue(s.classType().name());
                row.createCell(8).setCellValue(s.classroomCode());
                row.createCell(9).setCellValue(s.lecturerName());
                row.createCell(10).setCellValue(s.departmentCode());
                row.createCell(11).setCellValue(s.semesterNumber());
                row.createCell(12).setCellValue(s.sectionName());
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private boolean isActiveOnWeekDay(TimetableVersionEntity v, LocalDate weekStart, DayOfWeek day) {
        LocalDate date = weekStart.with(TemporalAdjusters.nextOrSame(day));
        return !date.isBefore(v.getEffectiveFrom()) && !date.isAfter(v.getEffectiveTo());
    }

    private ScheduleSlotDto toSlot(TimetableEntryEntity e, LocalDate today, LocalTime nowTime) {
        boolean isToday = e.getDayOfWeek() == today.getDayOfWeek()
                && !today.isBefore(e.getTimetableVersion().getEffectiveFrom())
                && !today.isAfter(e.getTimetableVersion().getEffectiveTo());
        boolean current = isToday && !nowTime.isBefore(e.getStartTime()) && nowTime.isBefore(e.getEndTime());
        boolean upcoming = isToday && nowTime.isBefore(e.getStartTime());
        TimetableVersionEntity tv = e.getTimetableVersion();
        List<String> coLabels = entryFacultyRepository.findByTimetableEntryIdOrderByDisplayOrderAsc(e.getId()).stream()
                .map(ef -> ef.getFacultyAssignment().getTeacher().getFirstName() + " "
                        + ef.getFacultyAssignment().getTeacher().getLastName()
                        + " (" + ef.getFacultyAssignment().getTeacher().getFacultyId().value() + ")")
                .toList();
        String lecturerName = e.getFacultyAssignment() != null
                ? e.getFacultyAssignment().getTeacher().getFirstName() + " "
                        + e.getFacultyAssignment().getTeacher().getLastName()
                : "Activity (No faculty assigned)";
        String facId = e.getFacultyAssignment() != null
                ? e.getFacultyAssignment().getTeacher().getFacultyId().value()
                : "";

        return new ScheduleSlotDto(
                e.getId(),
                tv.getId(),
                e.getFacultyAssignment() != null ? e.getFacultyAssignment().getId() : null,
                e.getDayOfWeek(),
                e.getPeriod().getPeriodNumber(),
                e.getPeriod().getLabel(),
                PeriodType.TEACHING,
                e.getStartTime(),
                e.getEndTime(),
                e.getSubject().getCode().value(),
                e.getSubject().getName(),
                e.getClassType(),
                e.getClassroom().getRoomCode(),
                e.getClassroom().getRoomName(),
                e.getClassroom().getBuilding(),
                lecturerName,
                facId,
                tv.getDepartment().getCode().value(),
                tv.getSemester().getSemesterNumber(),
                tv.getSection().getSectionName(),
                current,
                upcoming,
                false,
                null,
                null,
                null,
                null,
                coLabels,
                e.getBlockStartTime(),
                e.getBlockEndTime()
        );
    }

    private ScheduleSlotDto toAdjustedSlot(
            TimetableEntryEntity orig,
            TimetableDateOverrideEntity ov,
            LocalDate today,
            LocalTime nowTime
    ) {
        boolean isToday = ov.getOverrideDate().equals(today);
        boolean current = isToday && !nowTime.isBefore(ov.getEffectiveStartTime()) && nowTime.isBefore(ov.getEffectiveEndTime());
        boolean upcoming = isToday && nowTime.isBefore(ov.getEffectiveStartTime());
        TimetableVersionEntity tv = orig.getTimetableVersion();
        String origLecturer = orig.getFacultyAssignment() != null
                ? orig.getFacultyAssignment().getTeacher().getFirstName() + " "
                        + orig.getFacultyAssignment().getTeacher().getLastName()
                : "Unassigned Activity";

        return new ScheduleSlotDto(
                orig.getId(),
                tv.getId(),
                ov.getEffectiveFacultyAssignment() != null
                        ? ov.getEffectiveFacultyAssignment().getId()
                        : (orig.getFacultyAssignment() != null ? orig.getFacultyAssignment().getId() : null),
                ov.getOverrideDate().getDayOfWeek(),
                ov.getEffectivePeriod().getPeriodNumber(),
                ov.getEffectivePeriod().getLabel(),
                PeriodType.TEACHING,
                ov.getEffectiveStartTime(),
                ov.getEffectiveEndTime(),
                ov.getEffectiveSubject().getCode().value(),
                ov.getEffectiveSubject().getName(),
                orig.getClassType(),
                ov.getEffectiveClassroom().getRoomCode(),
                ov.getEffectiveClassroom().getRoomName(),
                ov.getEffectiveClassroom().getBuilding(),
                ov.getEffectiveTeacher().getFirstName() + " " + ov.getEffectiveTeacher().getLastName(),
                ov.getEffectiveTeacher().getFacultyId().value(),
                tv.getDepartment().getCode().value(),
                tv.getSemester().getSemesterNumber(),
                tv.getSection().getSectionName(),
                current,
                upcoming,
                true,
                ov.getOverrideType(),
                origLecturer,
                orig.getSubject().getCode().value(),
                ov.getOverrideDate()
        );
    }

    private List<PeriodDto> loadActivePeriods() {
        return periodRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
                .map(p -> new PeriodDto(p.getId(), p.getPeriodNumber(), p.getLabel(),
                        p.getStartTime(), p.getEndTime(), p.getPeriodType(), p.getDisplayOrder(), p.isActive()))
                .toList();
    }
}
