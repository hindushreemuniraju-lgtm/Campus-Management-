package com.smartcampus.attendance.persistence.repository;

import com.smartcampus.attendance.domain.CorrectionRequestStatus;
import com.smartcampus.attendance.persistence.entity.AttendanceCorrectionRequestEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceCorrectionRequestJpaRepository extends JpaRepository<AttendanceCorrectionRequestEntity, UUID> {

    @EntityGraph(attributePaths = {
            "attendanceRecord", "attendanceRecord.session", "attendanceRecord.session.subject",
            "attendanceRecord.session.section", "attendanceRecord.session.department",
            "attendanceRecord.session.teacher", "student", "reviewedByTeacher"
    })
    Optional<AttendanceCorrectionRequestEntity> findWithContextById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM AttendanceCorrectionRequestEntity r WHERE r.id = :id")
    Optional<AttendanceCorrectionRequestEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<AttendanceCorrectionRequestEntity> findByAttendanceRecordIdAndRequestStatus(
            UUID attendanceRecordId, CorrectionRequestStatus status);

    boolean existsByAttendanceRecordIdAndRequestStatus(UUID attendanceRecordId, CorrectionRequestStatus status);

    long countByRequestStatus(CorrectionRequestStatus status);

    @EntityGraph(attributePaths = {
            "attendanceRecord", "attendanceRecord.session", "attendanceRecord.session.subject",
            "attendanceRecord.session.section", "attendanceRecord.session.department",
            "attendanceRecord.session.teacher", "student", "reviewedByTeacher"
    })
    @Query("""
            SELECT r FROM AttendanceCorrectionRequestEntity r
            JOIN r.attendanceRecord ar
            JOIN ar.session s
            WHERE r.student.id = :studentId
              AND (:status IS NULL OR r.requestStatus = :status)
              AND (:subjectId IS NULL OR s.subject.id = :subjectId)
            """)
    Page<AttendanceCorrectionRequestEntity> findForStudentFiltered(
            @Param("studentId") UUID studentId,
            @Param("status") CorrectionRequestStatus status,
            @Param("subjectId") UUID subjectId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "attendanceRecord", "attendanceRecord.session", "attendanceRecord.session.subject",
            "attendanceRecord.session.section", "attendanceRecord.session.department",
            "attendanceRecord.session.teacher", "student", "reviewedByTeacher"
    })
    @Query("""
            SELECT r FROM AttendanceCorrectionRequestEntity r
            JOIN r.attendanceRecord ar
            JOIN ar.session s
            WHERE s.teacher.id = :teacherId
              AND (:status IS NULL OR r.requestStatus = :status)
              AND (:subjectId IS NULL OR s.subject.id = :subjectId)
              AND (:sectionId IS NULL OR s.section.id = :sectionId)
            """)
    Page<AttendanceCorrectionRequestEntity> findForTeacherFiltered(
            @Param("teacherId") UUID teacherId,
            @Param("status") CorrectionRequestStatus status,
            @Param("subjectId") UUID subjectId,
            @Param("sectionId") UUID sectionId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "attendanceRecord", "attendanceRecord.session", "attendanceRecord.session.subject",
            "attendanceRecord.session.section", "attendanceRecord.session.department",
            "attendanceRecord.session.teacher", "student", "reviewedByTeacher"
    })
    @Query("""
            SELECT r FROM AttendanceCorrectionRequestEntity r
            JOIN r.attendanceRecord ar
            JOIN ar.session s
            WHERE (:status IS NULL OR r.requestStatus = :status)
              AND (:departmentId IS NULL OR s.department.id = :departmentId)
            """)
    Page<AttendanceCorrectionRequestEntity> searchAdminRequests(
            @Param("status") CorrectionRequestStatus status,
            @Param("departmentId") UUID departmentId,
            Pageable pageable
    );

    @Modifying
    @Query("""
            UPDATE AttendanceCorrectionRequestEntity r
            SET r.requestStatus = com.smartcampus.attendance.domain.CorrectionRequestStatus.EXPIRED,
                r.expiredAt = :now
            WHERE r.requestStatus = com.smartcampus.attendance.domain.CorrectionRequestStatus.PENDING
              AND r.attendanceRecord.session.originalSubmittedAt <= :cutoffSubmittedAt
            """)
    int expirePendingOlderThan(@Param("cutoffSubmittedAt") Instant cutoffSubmittedAt, @Param("now") Instant now);

    List<AttendanceCorrectionRequestEntity> findByAttendanceRecordId(UUID attendanceRecordId);
}
