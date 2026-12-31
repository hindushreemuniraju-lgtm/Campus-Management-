package com.smartcampus.notification.persistence.repository;

import com.smartcampus.notification.domain.DeliveryStatus;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.persistence.entity.NotificationOutboxEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationOutboxJpaRepository extends JpaRepository<NotificationOutboxEntity, UUID> {

    boolean existsByDeduplicationKey(String deduplicationKey);

    @Query("""
            SELECT o.id FROM NotificationOutboxEntity o
            WHERE (
                (o.deliveryStatus IN (com.smartcampus.notification.domain.DeliveryStatus.PENDING,
                                      com.smartcampus.notification.domain.DeliveryStatus.RETRY_SCHEDULED)
                 AND o.nextAttemptAt <= :now)
                OR
                (o.deliveryStatus = com.smartcampus.notification.domain.DeliveryStatus.PROCESSING
                 AND o.claimExpiresAt <= :now)
            )
            ORDER BY o.nextAttemptAt ASC
            """)
    List<UUID> findEligibleOutboxIds(@Param("now") Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM NotificationOutboxEntity o WHERE o.id = :id")
    Optional<NotificationOutboxEntity> findByIdForUpdate(@Param("id") UUID id);

    long countByDeliveryStatus(DeliveryStatus status);

    @Query("""
            SELECT MIN(o.createdAt) FROM NotificationOutboxEntity o
            WHERE o.deliveryStatus IN (
                com.smartcampus.notification.domain.DeliveryStatus.PENDING,
                com.smartcampus.notification.domain.DeliveryStatus.RETRY_SCHEDULED,
                com.smartcampus.notification.domain.DeliveryStatus.PROCESSING
            )
            """)
    Instant findOldestPendingCreatedAt();

    @Query("""
            SELECT o.channel, o.deliveryStatus, COUNT(o)
            FROM NotificationOutboxEntity o
            GROUP BY o.channel, o.deliveryStatus
            """)
    List<Object[]> countByChannelAndStatus();

    Page<NotificationOutboxEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByEventTypeAndDeliveryStatus(NotificationEventType eventType, DeliveryStatus status);

    List<NotificationOutboxEntity> findTop50ByEventTypeOrderByCreatedAtDesc(NotificationEventType eventType);

    List<NotificationOutboxEntity> findByEventTypeAndDeliveryStatusIn(
            NotificationEventType eventType,
            Collection<DeliveryStatus> statuses
    );

    List<NotificationOutboxEntity> findByRecipientUserIdInAndEventTypeOrderByCreatedAtDesc(
            Collection<UUID> recipientUserIds,
            NotificationEventType eventType
    );

    Page<NotificationOutboxEntity> findByChannelAndDeliveryStatusOrderByCreatedAtDesc(
            NotificationChannel channel, DeliveryStatus status, Pageable pageable);
}
