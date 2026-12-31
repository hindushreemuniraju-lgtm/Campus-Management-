package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.domain.ImportJobStatus;
import com.smartcampus.timetable.persistence.entity.TimetableImportJobEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimetableImportJobJpaRepository extends JpaRepository<TimetableImportJobEntity, UUID> {
    Page<TimetableImportJobEntity> findByCreatedByOrderByCreatedAtDesc(String createdBy, Pageable pageable);
    Page<TimetableImportJobEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<TimetableImportJobEntity> findByExpiresAtBeforeAndJobStatusNotIn(Instant cutoff, List<ImportJobStatus> excluded);
    List<TimetableImportJobEntity> findByJobStatusIn(List<ImportJobStatus> statuses);
    List<TimetableImportJobEntity> findByTimetableVersionId(UUID timetableVersionId);
}
