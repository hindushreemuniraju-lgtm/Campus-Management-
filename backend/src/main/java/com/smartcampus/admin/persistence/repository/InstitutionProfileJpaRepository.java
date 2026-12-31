package com.smartcampus.admin.persistence.repository;

import com.smartcampus.admin.persistence.entity.InstitutionProfileEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstitutionProfileJpaRepository extends JpaRepository<InstitutionProfileEntity, UUID> {
}
