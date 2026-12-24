package com.smartcampus.student.persistence.repository;

import com.smartcampus.common.domain.DepartmentCode;
import com.smartcampus.common.domain.StudentStatus;
import com.smartcampus.common.domain.StudentUsn;
import com.smartcampus.student.persistence.entity.StudentEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentJpaRepository extends JpaRepository<StudentEntity, UUID> {

    Optional<StudentEntity> findByUsn(StudentUsn usn);

    boolean existsByUsn(StudentUsn usn);

    long countByStudentStatus(StudentStatus status);

    @Query("SELECT COUNT(s) FROM StudentEntity s WHERE s.createdAt >= :since")
    long countCreatedSince(@Param("since") Instant since);

    @Query("""
            SELECT d.code, d.name, COUNT(DISTINCT e.student.id)
            FROM StudentEnrollmentEntity e
            JOIN e.department d
            WHERE e.active = true
            GROUP BY d.code, d.name
            ORDER BY d.code
            """)
    List<Object[]> countActiveStudentsByDepartment();

    @Query("""
            SELECT sem.semesterNumber, COUNT(DISTINCT e.student.id)
            FROM StudentEnrollmentEntity e
            JOIN e.semester sem
            WHERE e.active = true
            GROUP BY sem.semesterNumber
            ORDER BY sem.semesterNumber
            """)
    List<Object[]> countActiveStudentsBySemester();

    Page<StudentEntity> findByStudentStatus(StudentStatus status, Pageable pageable);

    @Query("""
            SELECT s FROM StudentEntity s
            WHERE EXISTS (
                SELECT 1 FROM StudentEnrollmentEntity e
                JOIN e.department d
                WHERE e.student = s
                  AND e.active = true
                  AND d.code = :departmentCode
            )
            """)
    Page<StudentEntity> findActiveStudentsByDepartmentCode(
            @Param("departmentCode") DepartmentCode departmentCode,
            Pageable pageable
    );

    @Query("""
            SELECT s FROM StudentEntity s
            WHERE (:status IS NULL OR s.studentStatus = :status)
              AND (
                :search IS NULL OR :search = ''
                OR UPPER(CAST(s.usn AS string)) LIKE CONCAT('%', UPPER(:search), '%')
                OR UPPER(s.firstName) LIKE CONCAT('%', UPPER(:search), '%')
                OR UPPER(s.lastName) LIKE CONCAT('%', UPPER(:search), '%')
              )
              AND (
                :departmentCode IS NULL
                OR EXISTS (
                    SELECT 1 FROM StudentEnrollmentEntity e
                    JOIN e.department d
                    WHERE e.student = s AND e.active = true AND d.code = :departmentCode
                )
              )
              AND (
                :semesterNumber IS NULL
                OR EXISTS (
                    SELECT 1 FROM StudentEnrollmentEntity e
                    JOIN e.semester sem
                    WHERE e.student = s AND e.active = true AND sem.semesterNumber = :semesterNumber
                )
              )
              AND (
                :sectionName IS NULL OR :sectionName = ''
                OR EXISTS (
                    SELECT 1 FROM StudentEnrollmentEntity e
                    JOIN e.section sec
                    WHERE e.student = s AND e.active = true AND UPPER(sec.sectionName) = UPPER(:sectionName)
                )
              )
            """)
    Page<StudentEntity> searchDirectory(
            @Param("search") String search,
            @Param("departmentCode") DepartmentCode departmentCode,
            @Param("semesterNumber") Short semesterNumber,
            @Param("sectionName") String sectionName,
            @Param("status") StudentStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT DISTINCT e.student FROM StudentEnrollmentEntity e
            WHERE e.active = true
              AND e.section.id IN (
                  SELECT fa.section.id FROM FacultyAssignmentEntity fa
                  WHERE fa.teacher.id = :teacherId AND fa.active = true
              )
              AND (
                :search IS NULL OR :search = ''
                OR UPPER(CAST(e.student.usn AS string)) LIKE CONCAT('%', UPPER(:search), '%')
                OR UPPER(e.student.firstName) LIKE CONCAT('%', UPPER(:search), '%')
                OR UPPER(e.student.lastName) LIKE CONCAT('%', UPPER(:search), '%')
              )
            """)
    Page<StudentEntity> findStudentsAssignedToTeacher(
            @Param("teacherId") UUID teacherId,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
            SELECT COUNT(DISTINCT e.student.id) FROM StudentEnrollmentEntity e
            WHERE e.active = true
              AND e.section.id IN (
                  SELECT fa.section.id FROM FacultyAssignmentEntity fa
                  WHERE fa.teacher.id = :teacherId AND fa.active = true
              )
            """)
    long countDistinctStudentsAssignedToTeacher(@Param("teacherId") UUID teacherId);
}
