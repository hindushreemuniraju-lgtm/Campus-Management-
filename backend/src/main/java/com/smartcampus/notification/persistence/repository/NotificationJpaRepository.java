package com.smartcampus.notification.persistence.repository;

import com.smartcampus.notification.persistence.entity.NotificationEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, UUID> {
    Optional<NotificationEntity> findByDeduplicationKey(String deduplicationKey);
}
