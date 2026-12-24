package com.smartcampus.notification.persistence.repository;

import com.smartcampus.notification.domain.NotificationCategory;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.persistence.entity.NotificationPreferenceEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationPreferenceJpaRepository extends JpaRepository<NotificationPreferenceEntity, UUID> {

    List<NotificationPreferenceEntity> findByUserId(UUID userId);

    Optional<NotificationPreferenceEntity> findByUserIdAndChannelAndEventCategory(
            UUID userId, NotificationChannel channel, NotificationCategory eventCategory);
}
