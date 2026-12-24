package com.smartcampus.notification.persistence.repository;

import com.smartcampus.notification.persistence.entity.PushDeviceRegistrationEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PushDeviceRegistrationJpaRepository extends JpaRepository<PushDeviceRegistrationEntity, UUID> {
    List<PushDeviceRegistrationEntity> findByUserIdAndActiveTrue(UUID userId);
    Optional<PushDeviceRegistrationEntity> findByDeviceTokenHash(String deviceTokenHash);
}
