package com.smartcampus.timetable.controller;

import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.timetable.dto.TimetableDtos.ScheduleSlotDto;
import com.smartcampus.timetable.dto.TimetableDtos.TeacherTimetableResponse;
import com.smartcampus.timetable.service.PortalTimetableService;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teacher/timetable")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherTimetableController {

    private final PortalTimetableService portalService;
    private final Clock clock;

    public TeacherTimetableController(PortalTimetableService portalService, Clock clock) {
        this.portalService = portalService;
        this.clock = clock;
    }

    @GetMapping
    public ResponseEntity<?> getWeeklySchedule(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart
    ) {
        if (principal.getTeacherId() == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("PROFILE_NOT_FOUND", "Teacher profile not linked", List.of(), clock.instant()));
        }
        return ResponseEntity.ok(ApiResponse.ok(
                portalService.getTeacherSchedule(principal.getTeacherId(), weekStart), clock.instant()));
    }

    @GetMapping("/today")
    public ResponseEntity<?> getTodaySchedule(@AuthenticationPrincipal SmartCampusUserDetails principal) {
        if (principal.getTeacherId() == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("PROFILE_NOT_FOUND", "Teacher profile not linked", List.of(), clock.instant()));
        }
        TeacherTimetableResponse weekly = portalService.getTeacherSchedule(principal.getTeacherId(), null);
        List<ScheduleSlotDto> todaySlots = weekly.slots().stream()
                .filter(s -> s.dayOfWeek() == weekly.today().getDayOfWeek())
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(
                new TeacherTimetableResponse(
                        weekly.weekStart(), weekly.weekEnd(), weekly.today(), weekly.totalWeeklyHours(),
                        weekly.currentClass(), weekly.nextClass(), todaySlots, weekly.periods()),
                clock.instant()));
    }

    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart
    ) throws IOException {
        TeacherTimetableResponse weekly = portalService.getTeacherSchedule(principal.getTeacherId(), weekStart);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=teacher_timetable.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(portalService.exportSlotsCsv(principal.getUsername(), weekly.slots()));
    }

    @GetMapping("/export/xlsx")
    public ResponseEntity<byte[]> exportXlsx(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart
    ) throws IOException {
        TeacherTimetableResponse weekly = portalService.getTeacherSchedule(principal.getTeacherId(), weekStart);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=teacher_timetable.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(portalService.exportSlotsXlsx(principal.getUsername(), weekly.slots()));
    }
}
