package com.smartcampus.student.persistence.repository;

import com.smartcampus.student.persistence.entity.ParentEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParentJpaRepository extends JpaRepository<ParentEntity, UUID> {
}
