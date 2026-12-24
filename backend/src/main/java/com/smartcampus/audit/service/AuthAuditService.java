package com.smartcampus.audit.service;

import com.smartcampus.audit.persistence.entity.AuthenticationAuditLogEntity;
import com.smartcampus.audit.persistence.repository.AuthenticationAuditLogJpaRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records security-sensitive authentication and import events without logging
 * passwords, raw tokens, or sensitive personal data.
 */
@Service
public class AuthAuditService {

    private final AuthenticationAuditLogJpaRepository auditRepository;
    private final Clock clock;

    public AuthAuditService(AuthenticationAuditLogJpaRepository auditRepository, Clock clock) {
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String actorIdentifier, UUID targetUserId, String eventType, String outcome, String details) {
        AuthenticationAuditLogEntity entry = new AuthenticationAuditLogEntity(
                UUID.randomUUID(),
                actorIdentifier,
                targetUserId,
                eventType,
                outcome,
                details,
                clock.instant()
        );
        auditRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<AuthenticationAuditLogEntity> getRecentLogs(int page, int size) {
        return auditRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100))
        );
    }
}
