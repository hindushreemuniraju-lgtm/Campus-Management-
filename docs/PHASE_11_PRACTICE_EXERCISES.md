# SmartCampus — Phase 11 Practice Exercises

1. **Bounded Executor:** Modify `ThreadPoolAndBoundedExecutorLab.java` to queue 8 tasks with queue capacity 2 and observe `CallerRunsPolicy` running overflow tasks on `main`.
2. **LRU Cache:** Change `LruCacheConceptLab.java` capacity to `3` and verify which subject code is evicted when a 4th subject is inserted.
3. **Rate Limiter:** Extend `RateLimitingAlgorithmLab.java` to reset the `AtomicInteger` counter after a `1000 ms` window using `Clock.instant()`.
4. **Idempotency:** Add a composite key `(eventType, entityId, recipientId)` to `IdempotentOperationLab.java` and verify duplicate rejection.
