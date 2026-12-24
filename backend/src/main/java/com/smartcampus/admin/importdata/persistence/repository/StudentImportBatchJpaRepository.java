package com.smartcampus.admin.importdata.persistence.repository;

import com.smartcampus.admin.importdata.persistence.entity.StudentImportBatchEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentImportBatchJpaRepository extends JpaRepository<StudentImportBatchEntity, UUID> {
}
