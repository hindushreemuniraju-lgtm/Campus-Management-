package com.smartcampus.examination.persistence.repository;

import com.smartcampus.examination.domain.MarkResultStatus;
import com.smartcampus.examination.persistence.entity.AssessmentMarkEntity;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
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

public interface AssessmentMarkJpaRepository extends JpaRepository<AssessmentMarkEntity, UUID> {

    @EntityGraph(attributePaths = {"student", "enrollment"})
    List<AssessmentMarkEntity> findByAssessmentIdOrderByStudentUsnAsc(UUID assessmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM AssessmentMarkEntity m JOIN FETCH m.assessment a JOIN FETCH a.teacher JOIN FETCH m.student WHERE m.id = :id")
    Optional<AssessmentMarkEntity> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {
            "assessment", "assessment.subject", "assessment.academicYear",
            "assessment.department", "assessment.semester", "assessment.section",
            "assessment.policy", "assessment.component", "assessment.teacher"
    })
    @Query("""
            SELECT m FROM AssessmentMarkEntity m
            JOIN m.assessment a
            WHERE m.student.id = :studentId
              AND a.assessmentStatus = com.smartcampus.examination.domain.AssessmentStatus.PUBLISHED
              AND (:academicYearId IS NULL OR a.academicYear.id = :academicYearId)
              AND (:semesterId IS NULL OR a.semester.id = :semesterId)
              AND (:subjectId IS NULL OR a.subject.id = :subjectId)
              AND (:fromDate IS NULL OR a.assessmentDate >= :fromDate)
              AND (:toDate IS NULL OR a.assessmentDate <= :toDate)
            """)
    Page<AssessmentMarkEntity> findPublishedForStudent(
            @Param("studentId") UUID studentId,
            @Param("academicYearId") UUID academicYearId,
            @Param("semesterId") UUID semesterId,
            @Param("subjectId") UUID subjectId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "assessment", "assessment.subject", "assessment.academicYear",
            "assessment.department", "assessment.semester", "assessment.section",
            "assessment.policy", "assessment.component", "assessment.teacher"
    })
    @Query("""
            SELECT m FROM AssessmentMarkEntity m
            JOIN m.assessment a
            WHERE m.student.id = :studentId
              AND a.assessmentStatus = com.smartcampus.examination.domain.AssessmentStatus.PUBLISHED
              AND (:academicYearId IS NULL OR a.academicYear.id = :academicYearId)
              AND (:semesterId IS NULL OR a.semester.id = :semesterId)
            ORDER BY a.subject.code ASC, a.assessmentDate ASC
            """)
    List<AssessmentMarkEntity> findAllPublishedForStudent(
            @Param("studentId") UUID studentId,
            @Param("academicYearId") UUID academicYearId,
            @Param("semesterId") UUID semesterId
    );

    @Query("""
            SELECT a.department.code,
                   COUNT(m),
                   SUM(CASE WHEN m.resultStatus = com.smartcampus.examination.domain.MarkResultStatus.SCORED THEN 1 ELSE 0 END),
                   SUM(CASE WHEN m.resultStatus = com.smartcampus.examination.domain.MarkResultStatus.ABSENT THEN 1 ELSE 0 END),
                   AVG(CASE WHEN m.resultStatus = com.smartcampus.examination.domain.MarkResultStatus.SCORED THEN (m.rawMarks * 100.0 / a.maxMarks) ELSE NULL END)
            FROM AssessmentMarkEntity m
            JOIN m.assessment a
            WHERE a.assessmentStatus = com.smartcampus.examination.domain.AssessmentStatus.PUBLISHED
            GROUP BY a.department.code
            ORDER BY a.department.code ASC
            """)
    List<Object[]> aggregateDepartmentPerformance();

    @Query("""
            SELECT m.student.id, m.student.usn, m.student.firstName, m.student.lastName,
                   COUNT(m),
                   SUM(CASE WHEN m.resultStatus = com.smartcampus.examination.domain.MarkResultStatus.SCORED THEN 1 ELSE 0 END),
                   SUM(CASE WHEN m.resultStatus = com.smartcampus.examination.domain.MarkResultStatus.ABSENT THEN 1 ELSE 0 END),
                   AVG(CASE WHEN m.resultStatus = com.smartcampus.examination.domain.MarkResultStatus.SCORED THEN (m.rawMarks * 100.0 / a.maxMarks) ELSE NULL END)
            FROM AssessmentMarkEntity m
            JOIN m.assessment a
            WHERE a.assessmentStatus = com.smartcampus.examination.domain.AssessmentStatus.PUBLISHED
              AND (:departmentId IS NULL OR a.department.id = :departmentId)
              AND (:semesterId IS NULL OR a.semester.id = :semesterId)
              AND (:subjectId IS NULL OR a.subject.id = :subjectId)
            GROUP BY m.student.id, m.student.usn, m.student.firstName, m.student.lastName
            ORDER BY m.student.usn ASC
            """)
    List<Object[]> aggregateAdminStudentReport(
            @Param("departmentId") UUID departmentId,
            @Param("semesterId") UUID semesterId,
            @Param("subjectId") UUID subjectId
    );

    long countByAssessmentIdAndResultStatus(UUID assessmentId, MarkResultStatus status);
}
