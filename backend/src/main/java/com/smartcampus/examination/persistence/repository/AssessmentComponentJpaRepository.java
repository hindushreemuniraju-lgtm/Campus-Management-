package com.smartcampus.examination.persistence.repository;

import com.smartcampus.examination.persistence.entity.AssessmentComponentEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentComponentJpaRepository extends JpaRepository<AssessmentComponentEntity, UUID> {

    List<AssessmentComponentEntity> findByPolicyIdOrderByDisplayOrderAsc(UUID policyId);

    void deleteByPolicyId(UUID policyId);
}
