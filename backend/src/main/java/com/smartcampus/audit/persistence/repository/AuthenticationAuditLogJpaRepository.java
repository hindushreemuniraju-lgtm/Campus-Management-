package com.smartcampus.audit.persistence.repository;

import com.smartcampus.audit.persistence.entity.AuthenticationAuditLogEntity;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthenticationAuditLogJpaRepository extends JpaRepository<AuthenticationAuditLogEntity, UUID> {

    Page<AuthenticationAuditLogEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
