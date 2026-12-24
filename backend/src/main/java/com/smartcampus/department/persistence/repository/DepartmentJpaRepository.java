package com.smartcampus.department.persistence.repository;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.department.persistence.entity.DepartmentEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentJpaRepository extends JpaRepository<DepartmentEntity, UUID> {

    Optional<DepartmentEntity> findByCode(DepartmentCode code);

    boolean existsByCode(DepartmentCode code);

    long countByActiveTrue();

    Page<DepartmentEntity> findByNameContainingIgnoreCase(String name, Pageable pageable);
}
