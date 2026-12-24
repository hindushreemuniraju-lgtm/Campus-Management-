# SmartCampus — Correction Request Workflow

```mermaid
stateDiagram-v2
    [*] --> PENDING : Student submits request (< 24h)
    PENDING --> APPROVED : Responsible lecturer approves (< 24h)
    PENDING --> REJECTED : Responsible lecturer rejects (< 24h)
    PENDING --> EXPIRED : Deadline reached (>= 24h)
```

- Direct lecturer correction (`POST /api/v1/teacher/attendance/records/{id}/correct`) also atomically resolves any `PENDING` student request on that record to `APPROVED`.
- After correction, `totalConductedSessions` (denominator) remains unchanged while `present` increases by 1 and `absent` decreases by 1.
