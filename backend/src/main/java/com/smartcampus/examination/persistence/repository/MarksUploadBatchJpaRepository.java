package com.smartcampus.examination.persistence.repository;

import com.smartcampus.examination.persistence.entity.MarksUploadBatchEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MarksUploadBatchJpaRepository extends JpaRepository<MarksUploadBatchEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"assessment", "uploadedByTeacher"})
    @Query("SELECT b FROM MarksUploadBatchEntity b WHERE b.id = :id")
    Optional<MarksUploadBatchEntity> findByIdForUpdate(@Param("id") UUID id);
}
