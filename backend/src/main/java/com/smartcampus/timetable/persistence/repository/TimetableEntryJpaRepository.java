package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.persistence.entity.TimetableEntryEntity;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimetableEntryJpaRepository extends JpaRepository<TimetableEntryEntity, UUID> {

    boolean existsByClassroomId(UUID classroomId);

    boolean existsByPeriodId(UUID periodId);

    @EntityGraph(attributePaths = {
            "period", "subject", "classroom",
            "facultyAssignment", "facultyAssignment.teacher",
            "timetableVersion", "timetableVersion.section", "timetableVersion.department", "timetableVersion.semester", "timetableVersion.academicYear"
    })
    List<TimetableEntryEntity> findByTimetableVersionIdOrderByDayOfWeekAscStartTimeAsc(UUID timetableVersionId);

    @EntityGraph(attributePaths = {
            "period", "subject", "classroom",
            "facultyAssignment", "facultyAssignment.teacher",
            "timetableVersion", "timetableVersion.section", "timetableVersion.department", "timetableVersion.semester", "timetableVersion.academicYear"
    })
    @Query("""
            SELECT te FROM TimetableEntryEntity te
            JOIN te.timetableVersion tv
            WHERE tv.status = com.smartcampus.timetable.domain.TimetableStatus.PUBLISHED
              AND tv.id <> :excludeVersionId
              AND tv.effectiveFrom <= :effectiveTo
              AND :effectiveFrom <= tv.effectiveTo
            """)
    List<TimetableEntryEntity> findPublishedEntriesOverlappingRange(
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveTo") LocalDate effectiveTo,
            @Param("excludeVersionId") UUID excludeVersionId
    );

    @EntityGraph(attributePaths = {
            "period", "subject", "classroom",
            "facultyAssignment", "facultyAssignment.teacher",
            "timetableVersion", "timetableVersion.section", "timetableVersion.department", "timetableVersion.semester", "timetableVersion.academicYear"
    })
    @Query("""
            SELECT te FROM TimetableEntryEntity te
            JOIN te.timetableVersion tv
            JOIN te.facultyAssignment fa
            WHERE fa.teacher.id = :teacherId
              AND tv.status = com.smartcampus.timetable.domain.TimetableStatus.PUBLISHED
              AND tv.effectiveFrom <= :endDate
              AND :startDate <= tv.effectiveTo
            ORDER BY te.dayOfWeek ASC, te.startTime ASC
            """)
    List<TimetableEntryEntity> findPublishedForTeacherInDateRange(
            @Param("teacherId") UUID teacherId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @EntityGraph(attributePaths = {
            "period", "subject", "classroom",
            "facultyAssignment", "facultyAssignment.teacher",
            "timetableVersion", "timetableVersion.section", "timetableVersion.department", "timetableVersion.semester", "timetableVersion.academicYear"
    })
    @Query("""
            SELECT te FROM TimetableEntryEntity te
            JOIN te.timetableVersion tv
            WHERE tv.section.id = :sectionId
              AND tv.status = com.smartcampus.timetable.domain.TimetableStatus.PUBLISHED
              AND tv.effectiveFrom <= :endDate
              AND :startDate <= tv.effectiveTo
            ORDER BY te.dayOfWeek ASC, te.startTime ASC
            """)
    List<TimetableEntryEntity> findPublishedForSectionInDateRange(
            @Param("sectionId") UUID sectionId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            SELECT COUNT(te) FROM TimetableEntryEntity te
            JOIN te.timetableVersion tv
            WHERE tv.status = com.smartcampus.timetable.domain.TimetableStatus.PUBLISHED
            """)
    long countPublishedScheduledClasses();

    boolean existsByTimetableVersionIdAndDayOfWeekAndPeriodId(UUID timetableVersionId, DayOfWeek dayOfWeek, UUID periodId);
}
