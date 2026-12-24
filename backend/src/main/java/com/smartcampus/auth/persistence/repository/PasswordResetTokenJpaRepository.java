package com.smartcampus.auth.persistence.repository;

import com.smartcampus.auth.persistence.entity.PasswordResetTokenEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetTokenJpaRepository extends JpaRepository<PasswordResetTokenEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PasswordResetTokenEntity t JOIN FETCH t.user WHERE t.tokenHash = :tokenHash")
    Optional<PasswordResetTokenEntity> findForConsumptionByTokenHash(@Param("tokenHash") String tokenHash);
}
