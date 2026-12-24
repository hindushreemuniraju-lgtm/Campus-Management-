package com.smartcampus.subject.persistence.repository;

import com.smartcampus.common.domain.SubjectCode;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubjectJpaRepository extends JpaRepository<SubjectEntity, UUID> {

    Optional<SubjectEntity> findByCode(SubjectCode code);

    boolean existsByCode(SubjectCode code);

    Page<SubjectEntity> findByActiveTrue(Pageable pageable);
}
