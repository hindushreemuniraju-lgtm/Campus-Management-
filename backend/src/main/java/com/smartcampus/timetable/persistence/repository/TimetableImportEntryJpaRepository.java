package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimetableImportEntryJpaRepository extends JpaRepository<TimetableImportEntryEntity, UUID> {
    List<TimetableImportEntryEntity> findByImportJobIdOrderByRowIndexAsc(UUID importJobId);
    void deleteByImportJobId(UUID importJobId);
}
