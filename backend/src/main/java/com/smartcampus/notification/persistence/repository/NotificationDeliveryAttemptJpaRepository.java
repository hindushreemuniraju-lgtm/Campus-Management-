package com.smartcampus.notification.persistence.repository;

import com.smartcampus.notification.persistence.entity.NotificationDeliveryAttemptEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationDeliveryAttemptJpaRepository extends JpaRepository<NotificationDeliveryAttemptEntity, UUID> {

    List<NotificationDeliveryAttemptEntity> findByOutboxIdOrderByAttemptNumberDesc(UUID outboxId);

    @EntityGraph(attributePaths = {"outbox"})
    Page<NotificationDeliveryAttemptEntity> findAllByOrderByAttemptedAtDesc(Pageable pageable);
}
