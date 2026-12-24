package com.smartcampus.common.persistence.repository;

import com.smartcampus.common.persistence.entity.SectionEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SectionJpaRepository extends JpaRepository<SectionEntity, UUID> {

    @EntityGraph(attributePaths = {"department", "semester"})
    List<SectionEntity> findByDepartmentIdAndSemesterId(UUID departmentId, UUID semesterId);
}
