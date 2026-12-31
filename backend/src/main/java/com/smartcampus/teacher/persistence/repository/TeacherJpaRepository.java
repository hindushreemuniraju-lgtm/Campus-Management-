package com.smartcampus.teacher.persistence.repository;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.EmailAddress;
import com.smartcampus.common.domain.FacultyId;
import com.smartcampus.common.domain.TeacherStatus;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeacherJpaRepository extends JpaRepository<TeacherEntity, UUID> {

    @Override
    @EntityGraph(attributePaths = {"department"})
    List<TeacherEntity> findAll();

    @EntityGraph(attributePaths = {"department"})
    Optional<TeacherEntity> findByFacultyId(FacultyId facultyId);

    boolean existsByFacultyId(FacultyId facultyId);

    boolean existsByEmail(EmailAddress email);

    @EntityGraph(attributePaths = {"department"})
    Page<TeacherEntity> findByDepartmentCode(DepartmentCode code, Pageable pageable);

    @EntityGraph(attributePaths = {"department"})
    @Query("""
            SELECT t FROM TeacherEntity t
            WHERE (:status IS NULL OR t.teacherStatus = :status)
              AND (:departmentCode IS NULL OR t.department.code = :departmentCode)
              AND (
                :search IS NULL OR :search = ''
                OR UPPER(CAST(t.facultyId AS string)) LIKE CONCAT('%', UPPER(:search), '%')
                OR UPPER(t.firstName) LIKE CONCAT('%', UPPER(:search), '%')
                OR UPPER(t.lastName) LIKE CONCAT('%', UPPER(:search), '%')
              )
            """)
    Page<TeacherEntity> searchDirectory(
            @Param("search") String search,
            @Param("departmentCode") DepartmentCode departmentCode,
            @Param("status") TeacherStatus status,
            Pageable pageable
    );
}
