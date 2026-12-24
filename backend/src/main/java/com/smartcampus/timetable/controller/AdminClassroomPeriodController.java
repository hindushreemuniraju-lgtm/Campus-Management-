package com.smartcampus.timetable.controller;

import com.smartcampus.audit.service.AuthAuditService;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import com.smartcampus.timetable.domain.RoomType;
import com.smartcampus.timetable.dto.TimetableDtos.ClassroomDto;
import com.smartcampus.timetable.dto.TimetableDtos.CreateClassroomRequest;
import com.smartcampus.timetable.dto.TimetableDtos.CreatePeriodRequest;
import com.smartcampus.timetable.dto.TimetableDtos.PeriodDto;
import com.smartcampus.timetable.dto.TimetableDtos.UpdateClassroomRequest;
import com.smartcampus.timetable.dto.TimetableDtos.UpdatePeriodRequest;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.repository.ClassroomJpaRepository;
import com.smartcampus.timetable.persistence.repository.PeriodConfigurationJpaRepository;
import com.smartcampus.timetable.service.TimetableConflictService;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminClassroomPeriodController {

    private final ClassroomJpaRepository classroomRepository;
    private final PeriodConfigurationJpaRepository periodRepository;
    private final TimetableConflictService conflictService;
    private final AuthAuditService auditService;
    private final Clock clock;

    public AdminClassroomPeriodController(
            ClassroomJpaRepository classroomRepository,
            PeriodConfigurationJpaRepository periodRepository,
            TimetableConflictService conflictService,
            AuthAuditService auditService,
            Clock clock
    ) {
        this.classroomRepository = classroomRepository;
        this.periodRepository = periodRepository;
        this.conflictService = conflictService;
        this.auditService = auditService;
        this.clock = clock;
    }

    // --- Classrooms ---
    @GetMapping("/classrooms")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Page<ClassroomDto>>> listClassrooms(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) RoomType roomType,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageable = PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 100), Sort.by("roomCode").ascending());
        Page<ClassroomDto> result = classroomRepository.search(search, roomType, active, pageable)
                .map(this::toClassroomDto);
        return ResponseEntity.ok(ApiResponse.ok(result, clock.instant()));
    }

    @PostMapping("/classrooms")
    @Transactional
    public ResponseEntity<?> createClassroom(
            @Valid @RequestBody CreateClassroomRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        String code = req.roomCode().trim().toUpperCase();
        if (classroomRepository.existsByRoomCodeIgnoreCase(code)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_CLASSROOM", "Classroom code already exists: " + code, List.of(), clock.instant()));
        }
        ClassroomEntity saved = classroomRepository.save(new ClassroomEntity(
                UUID.randomUUID(), code, req.roomName(), req.building(), req.roomType(), req.capacity(), true));
        auditService.record(admin.getUsername(), saved.getId(), "CLASSROOM_CREATED", "SUCCESS", code);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(toClassroomDto(saved), clock.instant()));
    }

    @PatchMapping("/classrooms/{id}")
    @Transactional
    public ResponseEntity<?> updateClassroom(
            @PathVariable UUID id,
            @RequestBody UpdateClassroomRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        ClassroomEntity room = classroomRepository.findById(id).orElse(null);
        if (room == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("NOT_FOUND", "Classroom not found", List.of(), clock.instant()));
        }
        if (req.capacity() != null && req.capacity() <= 0) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_CAPACITY", "Classroom capacity must be positive", List.of(), clock.instant()));
        }
        room.update(req.roomName(), req.building(), req.roomType(), req.capacity(), req.active());
        classroomRepository.save(room);
        auditService.record(admin.getUsername(), id, "CLASSROOM_UPDATED", "SUCCESS", room.getRoomCode());
        return ResponseEntity.ok(ApiResponse.ok(toClassroomDto(room), clock.instant()));
    }

    // --- Periods ---
    @GetMapping("/periods")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<PeriodDto>>> listPeriods() {
        List<PeriodDto> list = periodRepository.findAllByOrderByDisplayOrderAsc().stream()
                .map(this::toPeriodDto)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(list, clock.instant()));
    }

    @PostMapping("/periods")
    @Transactional
    public ResponseEntity<?> createPeriod(
            @Valid @RequestBody CreatePeriodRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        if (!req.endTime().isAfter(req.startTime())) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_TIME_RANGE", "Period end time must be after start time", List.of(), clock.instant()));
        }
        if (periodRepository.existsByPeriodNumber(req.periodNumber())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("DUPLICATE_PERIOD", "Period number already exists: " + req.periodNumber(), List.of(), clock.instant()));
        }
        boolean overlaps = periodRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
                .anyMatch(p -> conflictService.intervalsOverlap(req.startTime(), req.endTime(), p.getStartTime(), p.getEndTime()));
        if (overlaps) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiError.of("OVERLAPPING_PERIOD", "Period time overlaps with an existing active period", List.of(), clock.instant()));
        }

        PeriodConfigurationEntity saved = periodRepository.save(new PeriodConfigurationEntity(
                UUID.randomUUID(), req.periodNumber(), req.label(), req.startTime(), req.endTime(),
                req.periodType(), req.displayOrder(), true));
        auditService.record(admin.getUsername(), saved.getId(), "PERIOD_CREATED", "SUCCESS",
                "P" + saved.getPeriodNumber() + " " + saved.getStartTime() + "-" + saved.getEndTime());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(toPeriodDto(saved), clock.instant()));
    }

    @PatchMapping("/periods/{id}")
    @Transactional
    public ResponseEntity<?> updatePeriod(
            @PathVariable UUID id,
            @RequestBody UpdatePeriodRequest req,
            @AuthenticationPrincipal SmartCampusUserDetails admin
    ) {
        PeriodConfigurationEntity period = periodRepository.findById(id).orElse(null);
        if (period == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiError.of("NOT_FOUND", "Period not found", List.of(), clock.instant()));
        }
        LocalTime nextStart = req.startTime() != null ? req.startTime() : period.getStartTime();
        LocalTime nextEnd = req.endTime() != null ? req.endTime() : period.getEndTime();
        if (!nextEnd.isAfter(nextStart)) {
            return ResponseEntity.badRequest()
                    .body(ApiError.of("INVALID_TIME_RANGE", "Period end time must be after start time", List.of(), clock.instant()));
        }
        boolean willBeActive = req.active() != null ? req.active() : period.isActive();
        if (willBeActive) {
            boolean overlaps = periodRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
                    .filter(p -> !p.getId().equals(id))
                    .anyMatch(p -> conflictService.intervalsOverlap(nextStart, nextEnd, p.getStartTime(), p.getEndTime()));
            if (overlaps) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(ApiError.of("OVERLAPPING_PERIOD", "Updated period overlaps with an existing active period", List.of(), clock.instant()));
            }
        }
        period.update(req.label(), req.startTime(), req.endTime(), req.periodType(), req.displayOrder(), req.active());
        periodRepository.save(period);
        auditService.record(admin.getUsername(), id, "PERIOD_UPDATED", "SUCCESS", "P" + period.getPeriodNumber());
        return ResponseEntity.ok(ApiResponse.ok(toPeriodDto(period), clock.instant()));
    }

    private ClassroomDto toClassroomDto(ClassroomEntity c) {
        return new ClassroomDto(c.getId(), c.getRoomCode(), c.getRoomName(), c.getBuilding(),
                c.getRoomType(), c.getCapacity(), c.isActive());
    }

    private PeriodDto toPeriodDto(PeriodConfigurationEntity p) {
        return new PeriodDto(p.getId(), p.getPeriodNumber(), p.getLabel(),
                p.getStartTime(), p.getEndTime(), p.getPeriodType(), p.getDisplayOrder(), p.isActive());
    }
}
