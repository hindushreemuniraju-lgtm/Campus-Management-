package com.smartcampus.attendance.persistence.repository;

import com.smartcampus.attendance.domain.AttendanceSessionStatus;
import com.smartcampus.attendance.persistence.entity.AttendanceSessionEntity;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceSessionJpaRepository extends JpaRepository<AttendanceSessionEntity, UUID> {

    @EntityGraph(attributePaths = {
            "timetableEntry", "academicYear", "department", "semester",
            "section", "subject", "facultyAssignment", "teacher"
    })
    Optional<AttendanceSessionEntity> findWithContextById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM AttendanceSessionEntity s WHERE s.id = :id")
    Optional<AttendanceSessionEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<AttendanceSessionEntity> findByTimetableEntryIdAndClassDate(UUID timetableEntryId, LocalDate classDate);

    long countByTimetableEntryId(UUID timetableEntryId);

    @Query("SELECT COUNT(s) FROM AttendanceSessionEntity s WHERE s.timetableEntry.timetableVersion.id = :versionId")
    long countByTimetableVersionId(@Param("versionId") UUID versionId);

    long countBySessionStatus(AttendanceSessionStatus status);

    @EntityGraph(attributePaths = {"department", "semester", "section", "subject", "teacher", "academicYear"})
    @Query("""
            SELECT s FROM AttendanceSessionEntity s
            WHERE s.teacher.id = :teacherId
              AND (:status IS NULL OR s.sessionStatus = :status)
              AND (:fromDate IS NULL OR s.classDate >= :fromDate)
              AND (:toDate IS NULL OR s.classDate <= :toDate)
            """)
    Page<AttendanceSessionEntity> findByTeacherFiltered(
            @Param("teacherId") UUID teacherId,
            @Param("status") AttendanceSessionStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"department", "semester", "section", "subject", "teacher", "academicYear"})
    @Query("""
            SELECT s FROM AttendanceSessionEntity s
            WHERE (:academicYearId IS NULL OR s.academicYear.id = :academicYearId)
              AND (:departmentId IS NULL OR s.department.id = :departmentId)
              AND (:semesterId IS NULL OR s.semester.id = :semesterId)
              AND (:sectionId IS NULL OR s.section.id = :sectionId)
              AND (:subjectId IS NULL OR s.subject.id = :subjectId)
              AND (:teacherId IS NULL OR s.teacher.id = :teacherId)
              AND (:status IS NULL OR s.sessionStatus = :status)
              AND (:fromDate IS NULL OR s.classDate >= :fromDate)
              AND (:toDate IS NULL OR s.classDate <= :toDate)
            """)
    Page<AttendanceSessionEntity> searchAdminSessions(
            @Param("academicYearId") UUID academicYearId,
            @Param("departmentId") UUID departmentId,
            @Param("semesterId") UUID semesterId,
            @Param("sectionId") UUID sectionId,
            @Param("subjectId") UUID subjectId,
            @Param("teacherId") UUID teacherId,
            @Param("status") AttendanceSessionStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );
}
