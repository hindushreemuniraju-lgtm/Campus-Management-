package com.smartcampus.examination.persistence.repository;

import com.smartcampus.examination.persistence.entity.MarksAmendmentAuditEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarksAmendmentAuditJpaRepository extends JpaRepository<MarksAmendmentAuditEntity, UUID> {

    @EntityGraph(attributePaths = {"assessment", "assessment.subject", "student", "teacher"})
    Page<MarksAmendmentAuditEntity> findAllByOrderByAmendedAtDesc(Pageable pageable);

    @EntityGraph(attributePaths = {"assessment", "assessment.subject", "student", "teacher"})
    List<MarksAmendmentAuditEntity> findByAssessmentIdOrderByAmendedAtDesc(UUID assessmentId);
}
