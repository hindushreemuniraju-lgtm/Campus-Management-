# SmartCampus — Java Concurrency Guide (Phase 10)

- **Pessimistic Row Claims:** `NotificationOutboxJpaRepository.findByIdForUpdate` (`PESSIMISTIC_WRITE`) ensures concurrent worker instances cannot process the same outbox row simultaneously.
- **Stale Claim Recovery:** Rows stuck in `PROCESSING` past `claim_expires_at` are safely reclaimed.
- **Labs:** `ExecutorServiceNotificationLab.java`, `CompletableFutureLab.java`, `ThreadSafetyAndConcurrencyLab.java`.
