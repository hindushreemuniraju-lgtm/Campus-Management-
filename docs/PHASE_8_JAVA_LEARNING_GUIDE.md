# Phase 8 Java Learning Guide

1. **`AttendanceCorrectionRulesLab.java`:** Boolean guard composition for lecturer-only `ABSENT -> PRESENT` rules.
2. **`DeadlineBoundaryLab.java`:** Why `isBefore` (exclusive) is required at `T + 24h`.
3. **`RequestStateTransitionLab.java`:** Terminal state protection (`PENDING -> APPROVED / REJECTED / EXPIRED`).
4. **`ImmutableAuditRecordLab.java`:** Immutable Java `record` for append-only audit snapshots.
5. **`ConcurrentCorrectionLab.java`:** Atomic compare-and-set / pessimistic locking against double-approval races.
6. **`FixedClockTestingLab.java`:** Deterministic `Clock.fixed` time-boundary verification.
