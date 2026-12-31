# SmartCampus — Phase 11 Java Learning Guide

All 12 standalone Java 21 examples under `learning/phase-11-security-and-performance/` executed cleanly (`exit code 0`):

1. `ThreadPoolAndBoundedExecutorLab.java` — Bounded `ThreadPoolExecutor` + `ArrayBlockingQueue` + `CallerRunsPolicy`.
2. `SynchronizationAndDeadlockLab.java` — Consistent `ReentrantLock` acquisition order to prevent deadlocks.
3. `ConcurrentCollectionsLab.java` — Thread-safe `ConcurrentHashMap.computeIfAbsent` + `AtomicInteger` rate counters.
4. `CompletableFutureTimeoutLab.java` — Non-blocking `.orTimeout(...)` + `.exceptionally(...)` fallback.
5. `ImmutabilityAndThreadSafetyLab.java` — Java `record` + defensive `List.copyOf(...)` for thread-safe DTOs.
6. `ExceptionAndResourceManagementLab.java` — Deterministic `try-with-resources` stream cleanup.
7. `MemoryAllocationAndGarbageCollectionLab.java` — Inspecting JVM heap metrics via `Runtime.getRuntime()`.
8. `JavaPerformanceMeasurementLab.java` — Microsecond timing via `System.nanoTime()`.
9. `LruCacheConceptLab.java` — Bounded LRU cache with `LinkedHashMap(accessOrder=true)` + `removeEldestEntry`.
10. `RateLimitingAlgorithmLab.java` — Atomic fixed-window login attempt throttling.
11. `PaginationAndBatchProcessingLab.java` — Fixed-size batch slicing to bound memory usage.
12. `IdempotentOperationLab.java` — Deduplication keys preventing duplicate outbox deliveries.
