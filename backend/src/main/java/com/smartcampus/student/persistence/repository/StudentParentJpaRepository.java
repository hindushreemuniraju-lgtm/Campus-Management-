package com.smartcampus.student.persistence.repository;

import com.smartcampus.student.persistence.entity.StudentParentEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentParentJpaRepository extends JpaRepository<StudentParentEntity, UUID> {

    @EntityGraph(attributePaths = {"parent"})
    List<StudentParentEntity> findByStudentId(UUID studentId);
}
