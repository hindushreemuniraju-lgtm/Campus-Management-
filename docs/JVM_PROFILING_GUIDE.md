# SmartCampus — JVM Profiling Guide & Observations (Phase 11)

## 1. Local Diagnostic Commands (`jcmd`)
```powershell
jcmd
jcmd <PID> GC.heap_info
jcmd <PID> Thread.print
```

## 2. Observed Live Baseline (`PID 35276`, Java `21.0.13.1`)
- **GC:** G1GC — `total 684032K` (~668 MB), `used 220318K` (~215 MB), `25 young` regions (`51200K`), `16 survivors` (`32768K`).
- **Metaspace:** `used 95123K` (~93 MB), `committed 96576K`.
- **Threads:** `28` live threads, `0` deadlocks.
- **Security:** Remote JMX/debugging ports remain disabled.
