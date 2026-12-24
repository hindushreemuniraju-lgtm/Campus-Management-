package com.smartcampus.student.persistence.repository;

import com.smartcampus.student.persistence.entity.StudentEnrollmentEntity;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentEnrollmentJpaRepository extends JpaRepository<StudentEnrollmentEntity, UUID> {

    @EntityGraph(attributePaths = {"department", "academicYear", "semester", "section"})
    List<StudentEnrollmentEntity> findByStudentIdOrderByEnrolledOnDesc(UUID studentId);

    @EntityGraph(attributePaths = {"department", "academicYear", "semester", "section"})
    Optional<StudentEnrollmentEntity> findByStudentIdAndActiveTrue(UUID studentId);

    @EntityGraph(attributePaths = {"department", "academicYear", "semester", "section"})
    List<StudentEnrollmentEntity> findByStudentIdInAndActiveTrue(Collection<UUID> studentIds);

    @EntityGraph(attributePaths = {"student"})
    @Query("""
            SELECT se FROM StudentEnrollmentEntity se
            JOIN se.student st
            WHERE se.section.id = :sectionId
              AND se.enrolledOn <= :classDate
              AND (se.endedOn IS NULL OR se.endedOn >= :classDate)
              AND st.studentStatus = com.smartcampus.common.domain.StudentStatus.ACTIVE
            ORDER BY st.usn ASC
            """)
    List<StudentEnrollmentEntity> findEligibleRosterForSectionOnDate(
            @Param("sectionId") UUID sectionId,
            @Param("classDate") LocalDate classDate
    );
}
