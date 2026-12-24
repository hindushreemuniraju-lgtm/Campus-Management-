package com.smartcampus.common.persistence.repository;

import com.smartcampus.common.persistence.entity.SemesterEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemesterJpaRepository extends JpaRepository<SemesterEntity, UUID> {

    Optional<SemesterEntity> findByAcademicYearIdAndSemesterNumber(UUID academicYearId, short semesterNumber);
}
