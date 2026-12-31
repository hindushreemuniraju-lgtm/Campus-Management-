package com.smartcampus.timetable.service;

import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableConflictDto;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryFacultyEntity;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import com.smartcampus.timetable.persistence.repository.TimetableEntryFacultyJpaRepository;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Centralized scheduling conflict detection engine using half-open intervals
 * {@code [startTime, endTime)}, recurring weekday intersection verification,
 * co-faculty conflict checks, and policy-gated activity verification.
 */
@Service
public class TimetableConflictService {

    private final TimetableEntryJpaRepository entryRepository;
    private final TimetableEntryFacultyJpaRepository entryFacultyRepository;

    public TimetableConflictService(
            TimetableEntryJpaRepository entryRepository,
            TimetableEntryFacultyJpaRepository entryFacultyRepository
    ) {
        this.entryRepository = entryRepository;
        this.entryFacultyRepository = entryFacultyRepository;
    }

    public boolean intervalsOverlap(LocalTime startA, LocalTime endA, LocalTime startB, LocalTime endB) {
        return startA.isBefore(endB) && startB.isBefore(endA);
    }

    public boolean hasOverlappingWeekdayOccurrence(
            LocalDate fromA,
            LocalDate toA,
            LocalDate fromB,
            LocalDate toB,
            DayOfWeek dayOfWeek
    ) {
        LocalDate overlapStart = fromA.isAfter(fromB) ? fromA : fromB;
        LocalDate overlapEnd = toA.isBefore(toB) ? toA : toB;
        if (overlapStart.isAfter(overlapEnd)) {
            return false;
        }
        LocalDate cursor = overlapStart;
        for (int i = 0; i < 7 && !cursor.isAfter(overlapEnd); i++) {
            if (cursor.getDayOfWeek() == dayOfWeek) {
                return true;
            }
            cursor = cursor.plusDays(1);
        }
        return false;
    }

    @Transactional(readOnly = true)
    public List<TimetableConflictDto> validateVersion(TimetableVersionEntity version, List<TimetableEntryEntity> entries) {
        return validateVersion(version, entries, Set.of());
    }

    @Transactional(readOnly = true)
    public List<TimetableConflictDto> validateVersion(
            TimetableVersionEntity version,
            List<TimetableEntryEntity> entries,
            Set<UUID> excludedVersionIds
    ) {
        return validateVersionWithExtraFaculty(version, entries, excludedVersionIds, Map.of());
    }

    @Transactional(readOnly = true)
    public List<TimetableConflictDto> validateVersionWithExtraFaculty(
            TimetableVersionEntity version,
            List<TimetableEntryEntity> entries,
            Set<UUID> excludedVersionIds,
            Map<UUID, List<FacultyAssignmentEntity>> candidateCoFaculty
    ) {
        List<TimetableConflictDto> conflicts = new ArrayList<>();
        Set<UUID> excluded = excludedVersionIds != null ? excludedVersionIds : Set.of();
        List<TimetableEntryEntity> publishedEntries = entryRepository.findPublishedEntriesOverlappingRange(
                version.getEffectiveFrom(),
                version.getEffectiveTo(),
                version.getId()
        ).stream()
                .filter(pub -> !excluded.contains(pub.getTimetableVersion().getId()))
                .toList();

        // Preload co-faculty mappings for both draft entries and overlapping published entries
        Set<UUID> allEntryIds = new HashSet<>();
        for (TimetableEntryEntity e : entries) allEntryIds.add(e.getId());
        for (TimetableEntryEntity p : publishedEntries) allEntryIds.add(p.getId());

        Map<UUID, List<FacultyAssignmentEntity>> coFacultyByEntry = new HashMap<>();
        if (!allEntryIds.isEmpty()) {
            for (TimetableEntryFacultyEntity ef : entryFacultyRepository.findByTimetableEntryIdInOrderByDisplayOrderAsc(allEntryIds)) {
                coFacultyByEntry
                        .computeIfAbsent(ef.getTimetableEntry().getId(), k -> new ArrayList<>())
                        .add(ef.getFacultyAssignment());
            }
        }
        candidateCoFaculty.forEach((k, v) -> coFacultyByEntry.put(k, new ArrayList<>(v)));

        for (int i = 0; i < entries.size(); i++) {
            TimetableEntryEntity entry = entries.get(i);
            List<FacultyAssignmentEntity> entryFaculty = allFacultyForEntry(entry, coFacultyByEntry);
            validateSingleEntryIntegrity(version, entry, entryFaculty, conflicts);

            for (int j = i + 1; j < entries.size(); j++) {
                TimetableEntryEntity other = entries.get(j);
                if (entry.getDayOfWeek() != other.getDayOfWeek()) continue;
                if (!intervalsOverlap(entry.getStartTime(), entry.getEndTime(), other.getStartTime(), other.getEndTime())) continue;
                conflicts.add(new TimetableConflictDto(
                        "SECTION_CONFLICT",
                        entry.getDayOfWeek(),
                        entry.getStartTime(),
                        entry.getEndTime(),
                        "Overlapping classes within this section timetable on " + entry.getDayOfWeek(),
                        other.getId()
                ));
            }

            Set<UUID> entryTeacherIds = new HashSet<>();
            for (FacultyAssignmentEntity fa : entryFaculty) {
                entryTeacherIds.add(fa.getTeacher().getId());
            }

            for (TimetableEntryEntity pub : publishedEntries) {
                if (pub.getDayOfWeek() != entry.getDayOfWeek()) continue;
                if (!intervalsOverlap(entry.getStartTime(), entry.getEndTime(), pub.getStartTime(), pub.getEndTime())) continue;
                TimetableVersionEntity pubVer = pub.getTimetableVersion();
                if (!hasOverlappingWeekdayOccurrence(
                        version.getEffectiveFrom(),
                        version.getEffectiveTo(),
                        pubVer.getEffectiveFrom(),
                        pubVer.getEffectiveTo(),
                        entry.getDayOfWeek()
                )) {
                    continue;
                }

                for (FacultyAssignmentEntity pubFa : allFacultyForEntry(pub, coFacultyByEntry)) {
                    if (entryTeacherIds.contains(pubFa.getTeacher().getId())) {
                        conflicts.add(new TimetableConflictDto(
                                "TEACHER_CONFLICT",
                                entry.getDayOfWeek(),
                                entry.getStartTime(),
                                entry.getEndTime(),
                                "Lecturer " + pubFa.getTeacher().getFacultyId().value()
                                        + " is already scheduled for " + pubVer.getDepartment().getCode().value()
                                        + " Sem " + pubVer.getSemester().getSemesterNumber()
                                        + " Sec " + pubVer.getSection().getSectionName(),
                                pub.getId()
                        ));
                    }
                }

                if (pub.getClassroom().getId().equals(entry.getClassroom().getId())) {
                    conflicts.add(new TimetableConflictDto(
                            "CLASSROOM_CONFLICT",
                            entry.getDayOfWeek(),
                            entry.getStartTime(),
                            entry.getEndTime(),
                            "Classroom " + entry.getClassroom().getRoomCode()
                                    + " is already occupied by " + pubVer.getDepartment().getCode().value()
                                    + " Sem " + pubVer.getSemester().getSemesterNumber()
                                    + " Sec " + pubVer.getSection().getSectionName(),
                            pub.getId()
                    ));
                }

                if (pubVer.getSection().getId().equals(version.getSection().getId())) {
                    conflicts.add(new TimetableConflictDto(
                            "SECTION_CONFLICT",
                            entry.getDayOfWeek(),
                            entry.getStartTime(),
                            entry.getEndTime(),
                            "Section already has a published class at this slot in version v" + pubVer.getVersionNumber(),
                            pub.getId()
                    ));
                }
            }
        }
        return conflicts;
    }

    private List<FacultyAssignmentEntity> allFacultyForEntry(
            TimetableEntryEntity entry,
            Map<UUID, List<FacultyAssignmentEntity>> coFacultyByEntry
    ) {
        List<FacultyAssignmentEntity> list = new ArrayList<>();
        if (entry.getFacultyAssignment() != null) {
            list.add(entry.getFacultyAssignment());
        }
        List<FacultyAssignmentEntity> extras = coFacultyByEntry.get(entry.getId());
        if (extras != null) {
            for (FacultyAssignmentEntity extra : extras) {
                if (extra != null && list.stream().noneMatch(f -> f.getId().equals(extra.getId()))) {
                    list.add(extra);
                }
            }
        }
        return list;
    }

    private void validateSingleEntryIntegrity(
            TimetableVersionEntity version,
            TimetableEntryEntity entry,
            List<FacultyAssignmentEntity> assignedFaculty,
            List<TimetableConflictDto> conflicts
    ) {
        if (entry.getDayOfWeek() == DayOfWeek.SUNDAY) {
            conflicts.add(new TimetableConflictDto(
                    "INVALID_DAY",
                    entry.getDayOfWeek(),
                    entry.getStartTime(),
                    entry.getEndTime(),
                    "Sunday scheduling is not supported; configure Monday–Saturday only.",
                    entry.getId()
            ));
        }

        PeriodConfigurationEntity period = entry.getPeriod();
        if (!period.isActive() || period.getPeriodType() == PeriodType.BREAK) {
            conflicts.add(new TimetableConflictDto(
                    "BREAK_CONFLICT",
                    entry.getDayOfWeek(),
                    entry.getStartTime(),
                    entry.getEndTime(),
                    "Classes cannot be scheduled during inactive or BREAK periods (" + period.getLabel() + ").",
                    entry.getId()
            ));
        }

        ClassroomEntity room = entry.getClassroom();
        if (!room.isActive()) {
            conflicts.add(new TimetableConflictDto(
                    "INACTIVE_CLASSROOM",
                    entry.getDayOfWeek(),
                    entry.getStartTime(),
                    entry.getEndTime(),
                    "Classroom " + room.getRoomCode() + " is inactive.",
                    entry.getId()
            ));
        }

        if (assignedFaculty.isEmpty()) {
            if (!entry.getClassType().isActivity() || entry.getFacultyExemptConfirmedBy() == null) {
                conflicts.add(new TimetableConflictDto(
                        "FACULTY_REQUIRED",
                        entry.getDayOfWeek(),
                        entry.getStartTime(),
                        entry.getEndTime(),
                        "An assigned faculty member is required unless this is a policy-permitted activity confirmed by an administrator.",
                        entry.getId()
                ));
            }
            return;
        }

        String slotLabel = entry.getDayOfWeek() + " P" + entry.getPeriod().getPeriodNumber()
                + " (" + entry.getSubject().getCode().value() + ")";
        String expectedSectionLabel = version.getSection().getDepartment().getCode().value()
                + " Sem " + version.getSection().getSemester().getSemesterNumber()
                + " Sec " + version.getSection().getSectionName();
        String expectedYearLabel = version.getAcademicYear().getYearLabel();

        for (FacultyAssignmentEntity fa : assignedFaculty) {
            List<String> errs = com.smartcampus.timetable.service.importer.TimetableDatabaseMatcher
                    .validateFacultyAssignmentForContext(
                            fa,
                            entry.getSubject().getId(),
                            entry.getSubject().getCode().value(),
                            version.getSection().getId(),
                            expectedSectionLabel,
                            version.getAcademicYear().getId(),
                            expectedYearLabel,
                            version.getEffectiveFrom(),
                            version.getEffectiveTo(),
                            slotLabel
                    );
            for (String msg : errs) {
                conflicts.add(new TimetableConflictDto(
                        "FACULTY_ASSIGNMENT_CONFLICT",
                        entry.getDayOfWeek(),
                        entry.getStartTime(),
                        entry.getEndTime(),
                        msg,
                        entry.getId()
                ));
            }
        }
    }

    @Transactional(readOnly = true)
    public List<TimetableConflictDto> validateCandidateEntry(
            TimetableVersionEntity version,
            UUID excludeEntryId,
            DayOfWeek dayOfWeek,
            PeriodConfigurationEntity period,
            FacultyAssignmentEntity assignment,
            ClassroomEntity classroom
    ) {
        return validateCandidateEntry(
                version,
                excludeEntryId,
                dayOfWeek,
                period,
                assignment,
                List.of(),
                classroom,
                assignment != null ? assignment.getSubject() : null,
                com.smartcampus.timetable.domain.ClassType.LECTURE,
                null
        );
    }

    @Transactional(readOnly = true)
    public List<TimetableConflictDto> validateCandidateEntry(
            TimetableVersionEntity version,
            UUID excludeEntryId,
            DayOfWeek dayOfWeek,
            PeriodConfigurationEntity period,
            FacultyAssignmentEntity assignment,
            List<FacultyAssignmentEntity> coFaculty,
            ClassroomEntity classroom,
            com.smartcampus.subject.persistence.entity.SubjectEntity subject,
            com.smartcampus.timetable.domain.ClassType classType,
            String facultyExemptConfirmedBy
    ) {
        UUID candidateId = excludeEntryId != null ? excludeEntryId : UUID.randomUUID();
        TimetableEntryEntity candidate = new TimetableEntryEntity(
                candidateId,
                version,
                dayOfWeek,
                period,
                period.getStartTime(),
                period.getEndTime(),
                subject,
                assignment,
                classroom,
                classType,
                null
        );
        if (assignment == null && facultyExemptConfirmedBy != null) {
            candidate.confirmFacultyExemption(facultyExemptConfirmedBy, java.time.Instant.now());
        }
        List<TimetableEntryEntity> existing = new ArrayList<>(
                entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(version.getId())
                        .stream()
                        .filter(e -> excludeEntryId == null || !e.getId().equals(excludeEntryId))
                        .toList()
        );
        existing.add(candidate);
        Map<UUID, List<FacultyAssignmentEntity>> extraMap = (coFaculty != null && !coFaculty.isEmpty())
                ? Map.of(candidateId, coFaculty)
                : Map.of();
        return validateVersionWithExtraFaculty(version, existing, Set.of(), extraMap).stream()
                .filter(c -> c.dayOfWeek() == dayOfWeek
                        && intervalsOverlap(period.getStartTime(), period.getEndTime(), c.startTime(), c.endTime()))
                .toList();
    }
}
