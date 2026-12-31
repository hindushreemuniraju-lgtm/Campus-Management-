package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.persistence.entity.TimetableDateOverrideEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimetableDateOverrideJpaRepository extends JpaRepository<TimetableDateOverrideEntity, UUID> {

    Optional<TimetableDateOverrideEntity> findByOriginalEntryIdAndOverrideDateAndActiveTrue(
            UUID originalEntryId,
            LocalDate overrideDate
    );

    @Query("""
            SELECT o FROM TimetableDateOverrideEntity o
            JOIN FETCH o.originalEntry oe
            JOIN FETCH o.effectiveTeacher et
            JOIN FETCH o.effectiveSubject es
            JOIN FETCH o.effectivePeriod ep
            JOIN FETCH o.effectiveClassroom ec
            WHERE o.active = TRUE
              AND o.overrideDate BETWEEN :fromDate AND :toDate
            """)
    List<TimetableDateOverrideEntity> findActiveInDateRange(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT o FROM TimetableDateOverrideEntity o
            JOIN FETCH o.originalEntry oe
            JOIN FETCH oe.timetableVersion tv
            JOIN FETCH tv.department
            JOIN FETCH tv.semester
            JOIN FETCH tv.section
            JOIN FETCH o.effectiveTeacher et
            JOIN FETCH o.effectiveSubject es
            JOIN FETCH o.effectivePeriod ep
            JOIN FETCH o.effectiveClassroom ec
            WHERE o.active = TRUE
              AND o.overrideDate = :date
              AND o.effectiveTeacher.id = :teacherId
            """)
    List<TimetableDateOverrideEntity> findActiveForEffectiveTeacherOnDate(
            @Param("teacherId") UUID teacherId,
            @Param("date") LocalDate date
    );

    @Query("SELECT COUNT(o) FROM TimetableDateOverrideEntity o WHERE o.originalEntry.id = :entryId")
    long countByEntryId(@Param("entryId") UUID entryId);

    @Query("SELECT COUNT(o) FROM TimetableDateOverrideEntity o WHERE o.originalEntry.timetableVersion.id = :versionId")
    long countByTimetableVersionId(@Param("versionId") UUID versionId);
}
