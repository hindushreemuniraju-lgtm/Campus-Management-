package com.smartcampus.teacher.persistence.repository;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FacultyAssignmentJpaRepository extends JpaRepository<FacultyAssignmentEntity, UUID> {

    @EntityGraph(attributePaths = {"teacher", "subject", "department", "section", "section.semester", "academicYear"})
    List<FacultyAssignmentEntity> findByTeacherIdAndActiveTrue(UUID teacherId);

    @EntityGraph(attributePaths = {"teacher", "subject", "department", "section", "section.semester", "academicYear"})
    List<FacultyAssignmentEntity> findBySectionIdAndActiveTrue(UUID sectionId);

    boolean existsByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId(
            UUID teacherId, UUID subjectId, UUID sectionId, UUID academicYearId);

    @EntityGraph(attributePaths = {"teacher", "subject", "department", "section", "section.semester", "academicYear"})
    java.util.Optional<FacultyAssignmentEntity> findByTeacherIdAndSubjectIdAndSectionIdAndAcademicYearId(
            UUID teacherId, UUID subjectId, UUID sectionId, UUID academicYearId);

    @EntityGraph(attributePaths = {"teacher", "subject", "department", "section", "section.semester", "academicYear"})
    @Query("""
            SELECT fa FROM FacultyAssignmentEntity fa
            WHERE (:activeOnly = false OR fa.active = true)
              AND (:teacherId IS NULL OR fa.teacher.id = :teacherId)
              AND (:departmentCode IS NULL OR fa.department.code = :departmentCode)
              AND (:subjectId IS NULL OR fa.subject.id = :subjectId)
              AND (:sectionId IS NULL OR fa.section.id = :sectionId)
            """)
    Page<FacultyAssignmentEntity> searchAssignments(
            @Param("teacherId") UUID teacherId,
            @Param("departmentCode") DepartmentCode departmentCode,
            @Param("subjectId") UUID subjectId,
            @Param("sectionId") UUID sectionId,
            @Param("activeOnly") boolean activeOnly,
            Pageable pageable
    );
}
