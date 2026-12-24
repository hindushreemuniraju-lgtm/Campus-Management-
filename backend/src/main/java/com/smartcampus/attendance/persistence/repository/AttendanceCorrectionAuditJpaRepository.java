package com.smartcampus.attendance.persistence.repository;

import com.smartcampus.attendance.domain.CorrectionOrigin;
import com.smartcampus.attendance.persistence.entity.AttendanceCorrectionAuditEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceCorrectionAuditJpaRepository extends JpaRepository<AttendanceCorrectionAuditEntity, UUID> {

    boolean existsByAttendanceRecordId(UUID attendanceRecordId);

    long countByCorrectionOrigin(CorrectionOrigin origin);

    @EntityGraph(attributePaths = {
            "attendanceRecord", "attendanceSession", "attendanceSession.subject",
            "attendanceSession.section", "attendanceSession.department",
            "student", "teacher", "correctionRequest"
    })
    @Query("""
            SELECT a FROM AttendanceCorrectionAuditEntity a
            JOIN a.attendanceSession s
            WHERE (:departmentId IS NULL OR s.department.id = :departmentId)
              AND (:subjectId IS NULL OR s.subject.id = :subjectId)
            """)
    Page<AttendanceCorrectionAuditEntity> searchAdminAudit(
            @Param("departmentId") UUID departmentId,
            @Param("subjectId") UUID subjectId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "attendanceRecord", "attendanceSession", "attendanceSession.subject",
            "attendanceSession.section", "attendanceSession.department",
            "student", "teacher", "correctionRequest"
    })
    List<AttendanceCorrectionAuditEntity> findTop200ByOrderByCorrectedAtDesc();
}
