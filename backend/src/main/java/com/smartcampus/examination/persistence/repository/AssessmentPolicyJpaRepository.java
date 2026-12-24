package com.smartcampus.examination.persistence.repository;

import com.smartcampus.common.domain.SubjectType;
import com.smartcampus.examination.domain.PolicyStatus;
import com.smartcampus.examination.persistence.entity.AssessmentPolicyEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssessmentPolicyJpaRepository extends JpaRepository<AssessmentPolicyEntity, UUID> {

    @EntityGraph(attributePaths = {"academicYear", "department"})
    List<AssessmentPolicyEntity> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"academicYear", "department"})
    Optional<AssessmentPolicyEntity> findWithContextById(UUID id);

    @Query("""
            SELECT COALESCE(MAX(p.versionNumber), 0)
            FROM AssessmentPolicyEntity p
            WHERE p.academicYear.id = :yearId
              AND ((:deptId IS NULL AND p.department IS NULL) OR p.department.id = :deptId)
              AND p.subjectType = :subjectType
            """)
    int findMaxVersionForContext(
            @Param("yearId") UUID yearId,
            @Param("deptId") UUID deptId,
            @Param("subjectType") SubjectType subjectType
    );

    @Query("""
            SELECT p FROM AssessmentPolicyEntity p
            WHERE p.academicYear.id = :yearId
              AND ((:deptId IS NULL AND p.department IS NULL) OR p.department.id = :deptId)
              AND p.subjectType = :subjectType
              AND p.policyStatus = :status
            """)
    Optional<AssessmentPolicyEntity> findExactContextByStatus(
            @Param("yearId") UUID yearId,
            @Param("deptId") UUID deptId,
            @Param("subjectType") SubjectType subjectType,
            @Param("status") PolicyStatus status
    );

    @EntityGraph(attributePaths = {"academicYear", "department"})
    @Query("""
            SELECT p FROM AssessmentPolicyEntity p
            WHERE p.academicYear.id = :yearId
              AND p.subjectType = :subjectType
              AND p.policyStatus = com.smartcampus.examination.domain.PolicyStatus.ACTIVE
              AND (p.department.id = :deptId OR p.department IS NULL)
            ORDER BY CASE WHEN p.department IS NOT NULL THEN 0 ELSE 1 END
            """)
    List<AssessmentPolicyEntity> findApplicableActivePolicies(
            @Param("yearId") UUID yearId,
            @Param("deptId") UUID deptId,
            @Param("subjectType") SubjectType subjectType
    );
}
