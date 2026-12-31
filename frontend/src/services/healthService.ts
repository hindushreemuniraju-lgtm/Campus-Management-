import type { ApiEnvelope, HealthStatusData } from '../types/health';

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ??
  (import.meta.env.PROD ? '/api/v1' : 'http://localhost:8080/api/v1');

export async function fetchBackendHealth(signal?: AbortSignal): Promise<HealthStatusData> {
  const response = await fetch(`${API_BASE_URL}/health`, {
    method: 'GET',
    headers: { Accept: 'application/json' },
    signal,
  });

  if (!response.ok && response.status !== 503) {
    throw new Error(`Backend responded with status ${response.status}`);
  }

  const body: ApiEnvelope<HealthStatusData> = await response.json();
  return body.data;
}
