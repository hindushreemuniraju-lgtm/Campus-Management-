package com.smartcampus.examination.persistence.repository;

import com.smartcampus.examination.domain.AssessmentStatus;
import com.smartcampus.examination.persistence.entity.AssessmentEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssessmentJpaRepository extends JpaRepository<AssessmentEntity, UUID> {

    @EntityGraph(attributePaths = {"facultyAssignment", "teacher", "subject", "academicYear", "department", "semester", "section", "policy", "component"})
    Optional<AssessmentEntity> findWithContextById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM AssessmentEntity a JOIN FETCH a.teacher JOIN FETCH a.subject JOIN FETCH a.section WHERE a.id = :id")
    Optional<AssessmentEntity> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"subject", "academicYear", "department", "semester", "section", "policy", "component", "teacher"})
    Page<AssessmentEntity> findByTeacherIdOrderByAssessmentDateDescCreatedAtDesc(UUID teacherId, Pageable pageable);

    @EntityGraph(attributePaths = {"subject", "academicYear", "department", "semester", "section", "policy", "component", "teacher"})
    @Query("""
            SELECT a FROM AssessmentEntity a
            WHERE (:departmentId IS NULL OR a.department.id = :departmentId)
              AND (:semesterId IS NULL OR a.semester.id = :semesterId)
              AND (:subjectId IS NULL OR a.subject.id = :subjectId)
              AND (:status IS NULL OR a.assessmentStatus = :status)
            """)
    Page<AssessmentEntity> searchAdminAssessments(
            @Param("departmentId") UUID departmentId,
            @Param("semesterId") UUID semesterId,
            @Param("subjectId") UUID subjectId,
            @Param("status") AssessmentStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT COUNT(a) > 0 FROM AssessmentEntity a
            WHERE a.facultyAssignment.id = :assignmentId
              AND a.component.id = :componentId
              AND a.assessmentStatus <> com.smartcampus.examination.domain.AssessmentStatus.ARCHIVED
            """)
    boolean existsActiveForAssignmentAndComponent(
            @Param("assignmentId") UUID assignmentId,
            @Param("componentId") UUID componentId
    );

    long countByAssessmentStatus(AssessmentStatus status);

    @Query("SELECT COUNT(a) FROM AssessmentEntity a WHERE a.teacher.id = :teacherId AND a.assessmentStatus = :status")
    long countByTeacherAndStatus(@Param("teacherId") UUID teacherId, @Param("status") AssessmentStatus status);

    @EntityGraph(attributePaths = {"subject", "component", "policy"})
    List<AssessmentEntity> findBySectionIdAndSubjectIdAndAssessmentStatusOrderByAssessmentDateAsc(
            UUID sectionId, UUID subjectId, AssessmentStatus status);
}
