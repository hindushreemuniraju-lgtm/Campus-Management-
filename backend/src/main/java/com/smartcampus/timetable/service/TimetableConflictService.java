package com.smartcampus.timetable.service;

import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.dto.TimetableDtos.TimetableConflictDto;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import com.smartcampus.timetable.persistence.repository.TimetableEntryJpaRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Centralized scheduling conflict detection engine using half-open intervals
 * {@code [startTime, endTime)} and recurring weekday intersection verification.
 */
@Service
public class TimetableConflictService {

    private final TimetableEntryJpaRepository entryRepository;

    public TimetableConflictService(TimetableEntryJpaRepository entryRepository) {
        this.entryRepository = entryRepository;
    }

    /**
     * Half-open interval overlap rule: {@code startA < endB && startB < endA}.
     * Adjacent slots (e.g. 09:00-10:00 and 10:00-11:00) do NOT overlap.
     */
    public boolean intervalsOverlap(LocalTime startA, LocalTime endA, LocalTime startB, LocalTime endB) {
        return startA.isBefore(endB) && startB.isBefore(endA);
    }

    /**
     * Verifies that two effective date ranges overlap AND that their intersection
     * contains at least one occurrence of {@code dayOfWeek}.
     */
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
        // Check up to 7 days from overlapStart to see if dayOfWeek occurs before overlapEnd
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
        List<TimetableConflictDto> conflicts = new ArrayList<>();
        List<TimetableEntryEntity> publishedEntries = entryRepository.findPublishedEntriesOverlappingRange(
                version.getEffectiveFrom(),
                version.getEffectiveTo(),
                version.getId()
        );

        for (int i = 0; i < entries.size(); i++) {
            TimetableEntryEntity entry = entries.get(i);
            validateSingleEntryIntegrity(version, entry, conflicts);

            // Check against other entries in the same draft/version
            for (int j = i + 1; j < entries.size(); j++) {
                TimetableEntryEntity other = entries.get(j);
                if (entry.getDayOfWeek() != other.getDayOfWeek()) {
                    continue;
                }
                if (!intervalsOverlap(entry.getStartTime(), entry.getEndTime(), other.getStartTime(), other.getEndTime())) {
                    continue;
                }
                conflicts.add(new TimetableConflictDto(
                        "SECTION_CONFLICT",
                        entry.getDayOfWeek(),
                        entry.getStartTime(),
                        entry.getEndTime(),
                        "Overlapping classes within this section timetable on " + entry.getDayOfWeek(),
                        other.getId()
                ));
            }

            // Check against active published entries across campus
            for (TimetableEntryEntity pub : publishedEntries) {
                if (pub.getDayOfWeek() != entry.getDayOfWeek()) {
                    continue;
                }
                if (!intervalsOverlap(entry.getStartTime(), entry.getEndTime(), pub.getStartTime(), pub.getEndTime())) {
                    continue;
                }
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

                if (pub.getFacultyAssignment().getTeacher().getId()
                        .equals(entry.getFacultyAssignment().getTeacher().getId())) {
                    conflicts.add(new TimetableConflictDto(
                            "TEACHER_CONFLICT",
                            entry.getDayOfWeek(),
                            entry.getStartTime(),
                            entry.getEndTime(),
                            "Lecturer " + entry.getFacultyAssignment().getTeacher().getFacultyId().value()
                                    + " is already scheduled for " + pubVer.getDepartment().getCode().value()
                                    + " Sem " + pubVer.getSemester().getSemesterNumber()
                                    + " Sec " + pubVer.getSection().getSectionName(),
                            pub.getId()
                    ));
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

    private void validateSingleEntryIntegrity(
            TimetableVersionEntity version,
            TimetableEntryEntity entry,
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

        FacultyAssignmentEntity fa = entry.getFacultyAssignment();
        if (!fa.isActive() || fa.getTeacher().getTeacherStatus() != TeacherStatus.ACTIVE) {
            conflicts.add(new TimetableConflictDto(
                    "FACULTY_ASSIGNMENT_CONFLICT",
                    entry.getDayOfWeek(),
                    entry.getStartTime(),
                    entry.getEndTime(),
                    "Faculty assignment or lecturer is inactive.",
                    entry.getId()
            ));
        }
        if (!fa.getSection().getId().equals(version.getSection().getId())
                || !fa.getSubject().getId().equals(entry.getSubject().getId())) {
            conflicts.add(new TimetableConflictDto(
                    "FACULTY_ASSIGNMENT_CONFLICT",
                    entry.getDayOfWeek(),
                    entry.getStartTime(),
                    entry.getEndTime(),
                    "Faculty assignment does not match the section or subject.",
                    entry.getId()
            ));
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
        TimetableEntryEntity candidate = new TimetableEntryEntity(
                excludeEntryId != null ? excludeEntryId : UUID.randomUUID(),
                version,
                dayOfWeek,
                period,
                period.getStartTime(),
                period.getEndTime(),
                assignment.getSubject(),
                assignment,
                classroom,
                com.smartcampus.timetable.domain.ClassType.LECTURE,
                null
        );
        List<TimetableEntryEntity> existing = new ArrayList<>(
                entryRepository.findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(version.getId())
                        .stream()
                        .filter(e -> excludeEntryId == null || !e.getId().equals(excludeEntryId))
                        .toList()
        );
        existing.add(candidate);
        return validateVersion(version, existing).stream()
                .filter(c -> c.dayOfWeek() == dayOfWeek
                        && intervalsOverlap(period.getStartTime(), period.getEndTime(), c.startTime(), c.endTime()))
                .toList();
    }
}
