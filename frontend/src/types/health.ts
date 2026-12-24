export interface HealthStatusData {
  status: 'UP' | 'DEGRADED' | string;
  application: string;
  phase: string;
  database: 'CONNECTED' | 'UNREACHABLE' | string;
  timestamp: string;
}

export interface ApiEnvelope<T> {
  success: boolean;
  data: T;
  timestamp: string;
}
