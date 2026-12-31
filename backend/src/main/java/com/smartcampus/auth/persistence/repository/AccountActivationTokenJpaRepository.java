package com.smartcampus.auth.persistence.repository;

import com.smartcampus.auth.persistence.entity.AccountActivationTokenEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountActivationTokenJpaRepository extends JpaRepository<AccountActivationTokenEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM AccountActivationTokenEntity t JOIN FETCH t.user WHERE t.tokenHash = :tokenHash")
    Optional<AccountActivationTokenEntity> findForConsumptionByTokenHash(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("""
            UPDATE AccountActivationTokenEntity t
            SET t.consumedAt = :now
            WHERE t.user.id = :userId AND t.consumedAt IS NULL
            """)
    int invalidateActiveTokensForUser(@Param("userId") UUID userId, @Param("now") Instant now);

    Optional<AccountActivationTokenEntity> findTopByUserIdOrderByCreatedAtDesc(UUID userId);

    List<AccountActivationTokenEntity> findByUserIdIn(Collection<UUID> userIds);
}
