package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.domain.TimetableStatus;
import com.smartcampus.timetable.persistence.entity.TimetableVersionEntity;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimetableVersionJpaRepository extends JpaRepository<TimetableVersionEntity, UUID> {

    long countByStatus(TimetableStatus status);

    @EntityGraph(attributePaths = {"academicYear", "semester", "department", "section"})
    Optional<TimetableVersionEntity> findWithContextById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT tv FROM TimetableVersionEntity tv WHERE tv.id = :id")
    Optional<TimetableVersionEntity> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT COALESCE(MAX(tv.versionNumber), 0) FROM TimetableVersionEntity tv WHERE tv.section.id = :sectionId AND tv.academicYear.id = :academicYearId")
    int findMaxVersionNumber(@Param("sectionId") UUID sectionId, @Param("academicYearId") UUID academicYearId);

    @EntityGraph(attributePaths = {"academicYear", "semester", "department", "section"})
    List<TimetableVersionEntity> findBySectionIdAndAcademicYearIdOrderByVersionNumberDesc(UUID sectionId, UUID academicYearId);

    boolean existsByReplacesVersionId(UUID versionId);

    boolean existsByReplacedByVersionId(UUID versionId);

    @EntityGraph(attributePaths = {"academicYear", "semester", "department", "section"})
    @Query("""
            SELECT tv FROM TimetableVersionEntity tv
            WHERE (:academicYearId IS NULL OR tv.academicYear.id = :academicYearId)
              AND (:departmentId IS NULL OR tv.department.id = :departmentId)
              AND (:semesterId IS NULL OR tv.semester.id = :semesterId)
              AND (:sectionId IS NULL OR tv.section.id = :sectionId)
              AND (:status IS NULL OR tv.status = :status)
            """)
    Page<TimetableVersionEntity> search(
            @Param("academicYearId") UUID academicYearId,
            @Param("departmentId") UUID departmentId,
            @Param("semesterId") UUID semesterId,
            @Param("sectionId") UUID sectionId,
            @Param("status") TimetableStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT tv FROM TimetableVersionEntity tv
            WHERE tv.section.id = :sectionId
              AND tv.status = com.smartcampus.timetable.domain.TimetableStatus.PUBLISHED
              AND tv.id <> :excludeId
              AND tv.effectiveFrom <= :effectiveTo
              AND :effectiveFrom <= tv.effectiveTo
            """)
    List<TimetableVersionEntity> findOverlappingPublishedForSection(
            @Param("sectionId") UUID sectionId,
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveTo") LocalDate effectiveTo,
            @Param("excludeId") UUID excludeId
    );

    @EntityGraph(attributePaths = {"academicYear", "semester", "department", "section"})
    @Query("""
            SELECT tv FROM TimetableVersionEntity tv
            WHERE tv.section.id = :sectionId
              AND tv.status = com.smartcampus.timetable.domain.TimetableStatus.PUBLISHED
              AND tv.effectiveFrom <= :targetDate
              AND tv.effectiveTo >= :targetDate
            ORDER BY tv.versionNumber DESC
            """)
    List<TimetableVersionEntity> findActivePublishedForSectionOnDate(
            @Param("sectionId") UUID sectionId,
            @Param("targetDate") LocalDate targetDate
    );
}
