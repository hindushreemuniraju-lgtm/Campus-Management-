package com.smartcampus.attendance.persistence.repository;

import com.smartcampus.attendance.persistence.entity.AttendanceRecordEntity;
import com.smartcampus.common.domain.AttendanceStatus;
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

public interface AttendanceRecordJpaRepository extends JpaRepository<AttendanceRecordEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM AttendanceRecordEntity r JOIN FETCH r.session s JOIN FETCH s.teacher JOIN FETCH r.student WHERE r.id = :id")
    Optional<AttendanceRecordEntity> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"student", "enrollment"})
    List<AttendanceRecordEntity> findBySessionIdOrderByStudentUsnAsc(UUID sessionId);

    long countBySessionIdAndCurrentStatus(UUID sessionId, AttendanceStatus status);

    @Query("""
            SELECT COUNT(r),
                   SUM(CASE WHEN r.currentStatus = com.smartcampus.common.domain.AttendanceStatus.PRESENT THEN 1 ELSE 0 END)
            FROM AttendanceRecordEntity r
            JOIN r.session s
            WHERE r.student.id = :studentId
              AND s.sessionStatus = com.smartcampus.attendance.domain.AttendanceSessionStatus.SUBMITTED
            """)
    List<Object[]> aggregateOverallForStudent(@Param("studentId") UUID studentId);

    @Query("""
            SELECT s.subject.id, s.subject.code, s.subject.name,
                   COUNT(r),
                   SUM(CASE WHEN r.currentStatus = com.smartcampus.common.domain.AttendanceStatus.PRESENT THEN 1 ELSE 0 END)
            FROM AttendanceRecordEntity r
            JOIN r.session s
            WHERE r.student.id = :studentId
              AND s.sessionStatus = com.smartcampus.attendance.domain.AttendanceSessionStatus.SUBMITTED
              AND (:academicYearId IS NULL OR s.academicYear.id = :academicYearId)
              AND (:semesterId IS NULL OR s.semester.id = :semesterId)
            GROUP BY s.subject.id, s.subject.code, s.subject.name
            ORDER BY s.subject.code ASC
            """)
    List<Object[]> aggregateBySubjectForStudent(
            @Param("studentId") UUID studentId,
            @Param("academicYearId") UUID academicYearId,
            @Param("semesterId") UUID semesterId
    );

    @EntityGraph(attributePaths = {"session", "session.subject", "session.section", "session.department", "session.teacher", "session.semester", "session.academicYear"})
    @Query("""
            SELECT r FROM AttendanceRecordEntity r
            JOIN r.session s
            WHERE r.student.id = :studentId
              AND s.sessionStatus = com.smartcampus.attendance.domain.AttendanceSessionStatus.SUBMITTED
              AND (:subjectId IS NULL OR s.subject.id = :subjectId)
              AND (:status IS NULL OR r.currentStatus = :status)
              AND (:fromDate IS NULL OR s.classDate >= :fromDate)
              AND (:toDate IS NULL OR s.classDate <= :toDate)
            """)
    Page<AttendanceRecordEntity> findStudentSubmittedHistory(
            @Param("studentId") UUID studentId,
            @Param("subjectId") UUID subjectId,
            @Param("status") AttendanceStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @Query("""
            SELECT s.department.code,
                   COUNT(r),
                   SUM(CASE WHEN r.currentStatus = com.smartcampus.common.domain.AttendanceStatus.PRESENT THEN 1 ELSE 0 END)
            FROM AttendanceRecordEntity r
            JOIN r.session s
            WHERE s.sessionStatus = com.smartcampus.attendance.domain.AttendanceSessionStatus.SUBMITTED
              AND (:fromDate IS NULL OR s.classDate >= :fromDate)
              AND (:toDate IS NULL OR s.classDate <= :toDate)
            GROUP BY s.department.code
            ORDER BY s.department.code ASC
            """)
    List<Object[]> aggregateByDepartment(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT r.student.id, r.student.usn, r.student.firstName, r.student.lastName,
                   COUNT(r),
                   SUM(CASE WHEN r.currentStatus = com.smartcampus.common.domain.AttendanceStatus.PRESENT THEN 1 ELSE 0 END)
            FROM AttendanceRecordEntity r
            JOIN r.session s
            WHERE s.sessionStatus = com.smartcampus.attendance.domain.AttendanceSessionStatus.SUBMITTED
              AND (:departmentId IS NULL OR s.department.id = :departmentId)
              AND (:sectionId IS NULL OR s.section.id = :sectionId)
              AND (:fromDate IS NULL OR s.classDate >= :fromDate)
              AND (:toDate IS NULL OR s.classDate <= :toDate)
            GROUP BY r.student.id, r.student.usn, r.student.firstName, r.student.lastName
            ORDER BY r.student.usn ASC
            """)
    List<Object[]> aggregateStudentsForAdminReport(
            @Param("departmentId") UUID departmentId,
            @Param("sectionId") UUID sectionId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT r.student.id, s.subject.id,
                   COUNT(r),
                   SUM(CASE WHEN r.currentStatus = com.smartcampus.common.domain.AttendanceStatus.PRESENT THEN 1 ELSE 0 END)
            FROM AttendanceRecordEntity r
            JOIN r.session s
            WHERE s.sessionStatus = com.smartcampus.attendance.domain.AttendanceSessionStatus.SUBMITTED
              AND (:departmentId IS NULL OR s.department.id = :departmentId)
              AND (:sectionId IS NULL OR s.section.id = :sectionId)
              AND (:fromDate IS NULL OR s.classDate >= :fromDate)
              AND (:toDate IS NULL OR s.classDate <= :toDate)
            GROUP BY r.student.id, s.subject.id
            """)
    List<Object[]> aggregateStudentSubjectsForAdminReport(
            @Param("departmentId") UUID departmentId,
            @Param("sectionId") UUID sectionId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );
}
