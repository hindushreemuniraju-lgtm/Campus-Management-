package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.domain.AdjustmentStatus;
import com.smartcampus.timetable.persistence.entity.ClassAdjustmentRequestEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClassAdjustmentRequestJpaRepository extends JpaRepository<ClassAdjustmentRequestEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ClassAdjustmentRequestEntity r WHERE r.id = :id")
    Optional<ClassAdjustmentRequestEntity> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT COUNT(r) > 0 FROM ClassAdjustmentRequestEntity r
            WHERE r.sourceEntry.id = :entryId
              AND r.sourceDate = :date
              AND r.requestStatus = com.smartcampus.timetable.domain.AdjustmentStatus.PENDING
            """)
    boolean existsPendingForEntryAndDate(@Param("entryId") UUID entryId, @Param("date") LocalDate date);

    List<ClassAdjustmentRequestEntity> findByReceivingTeacherIdOrderByCreatedAtDesc(UUID teacherId);
    List<ClassAdjustmentRequestEntity> findByRequestingTeacherIdOrderByCreatedAtDesc(UUID teacherId);

    @Query("""
            SELECT r FROM ClassAdjustmentRequestEntity r
            WHERE (:status IS NULL OR r.requestStatus = :status)
            ORDER BY r.createdAt DESC
            """)
    Page<ClassAdjustmentRequestEntity> findFiltered(@Param("status") AdjustmentStatus status, Pageable pageable);

    List<ClassAdjustmentRequestEntity> findByRequestStatusAndExpiresAtBefore(AdjustmentStatus status, Instant cutoff);

    @Query("""
            SELECT COUNT(r) FROM ClassAdjustmentRequestEntity r
            WHERE r.sourceEntry.id = :entryId
               OR (r.targetEntry IS NOT NULL AND r.targetEntry.id = :entryId)
            """)
    long countByEntryId(@Param("entryId") UUID entryId);

    @Query("""
            SELECT COUNT(r) FROM ClassAdjustmentRequestEntity r
            WHERE r.sourceEntry.timetableVersion.id = :versionId
               OR (r.targetEntry IS NOT NULL AND r.targetEntry.timetableVersion.id = :versionId)
            """)
    long countByTimetableVersionId(@Param("versionId") UUID versionId);
}
