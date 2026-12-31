package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.persistence.entity.TimetableUploadBatchEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimetableUploadBatchJpaRepository extends JpaRepository<TimetableUploadBatchEntity, UUID> {

    List<TimetableUploadBatchEntity> findTop20ByOrderByUploadedAtDesc();

    List<TimetableUploadBatchEntity> findByTimetableVersionId(UUID timetableVersionId);
}
