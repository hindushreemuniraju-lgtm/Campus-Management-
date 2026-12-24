package com.smartcampus.admin.importdata.persistence.repository;

import com.smartcampus.admin.importdata.persistence.entity.StudentImportRowEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentImportRowJpaRepository extends JpaRepository<StudentImportRowEntity, UUID> {

    Page<StudentImportRowEntity> findByBatchIdOrderByRowNumberAsc(UUID batchId, Pageable pageable);

    List<StudentImportRowEntity> findByBatchIdAndValidFalseOrderByRowNumberAsc(UUID batchId);

    List<StudentImportRowEntity> findByBatchIdOrderByRowNumberAsc(UUID batchId);
}
