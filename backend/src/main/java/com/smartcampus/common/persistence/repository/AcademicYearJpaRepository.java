package com.smartcampus.common.persistence.repository;

import com.smartcampus.common.persistence.entity.AcademicYearEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicYearJpaRepository extends JpaRepository<AcademicYearEntity, UUID> {

    Optional<AcademicYearEntity> findByYearLabel(String yearLabel);
}
