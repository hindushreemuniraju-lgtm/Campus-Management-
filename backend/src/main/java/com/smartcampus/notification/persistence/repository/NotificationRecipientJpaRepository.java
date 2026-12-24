package com.smartcampus.notification.persistence.repository;

import com.smartcampus.notification.domain.NotificationEventType;
import com.smartcampus.notification.persistence.entity.NotificationRecipientEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRecipientJpaRepository extends JpaRepository<NotificationRecipientEntity, UUID> {

    @EntityGraph(attributePaths = {"notification"})
    @Query("""
            SELECT nr FROM NotificationRecipientEntity nr
            JOIN nr.notification n
            WHERE nr.recipientUserId = :userId
              AND (:unreadOnly = false OR nr.readAt IS NULL)
              AND (:eventTypes IS NULL OR n.eventType IN :eventTypes)
            """)
    Page<NotificationRecipientEntity> findUserInbox(
            @Param("userId") UUID userId,
            @Param("unreadOnly") boolean unreadOnly,
            @Param("eventTypes") Collection<NotificationEventType> eventTypes,
            Pageable pageable
    );

    long countByRecipientUserIdAndReadAtIsNull(UUID recipientUserId);

    @EntityGraph(attributePaths = {"notification"})
    Optional<NotificationRecipientEntity> findByIdAndRecipientUserId(UUID id, UUID recipientUserId);

    @Modifying
    @Query("""
            UPDATE NotificationRecipientEntity nr
            SET nr.readAt = :now
            WHERE nr.recipientUserId = :userId AND nr.readAt IS NULL
            """)
    int markAllReadForUser(@Param("userId") UUID userId, @Param("now") Instant now);
}
