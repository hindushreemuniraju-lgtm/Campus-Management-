package com.smartcampus.notification.persistence.repository;

import com.smartcampus.notification.persistence.entity.NotificationAuditLogEntity;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationAuditLogJpaRepository extends JpaRepository<NotificationAuditLogEntity, UUID> {
    Page<NotificationAuditLogEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
